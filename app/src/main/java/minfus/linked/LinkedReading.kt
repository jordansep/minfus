package minfus.linked

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.domain.source.interactor.GetIncognitoState
import eu.kanade.domain.track.model.toDbTrack
import eu.kanade.domain.track.model.toDomainTrack
import eu.kanade.domain.track.service.TrackPreferences
import eu.kanade.tachiyomi.data.track.Tracker
import eu.kanade.tachiyomi.data.track.TrackerManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.chapter.interactor.UpdateChapter
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.chapter.model.ChapterUpdate
import tachiyomi.domain.manga.interactor.GetMangaWithChapters
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.track.interactor.GetTracks
import tachiyomi.domain.track.interactor.UpsertTrack
import tachiyomi.domain.track.model.Track
import eu.kanade.tachiyomi.data.database.models.Track as DbTrack

// Not SetReadStatus: it deletes downloads with "remove after marked as read" on, which Mihon's automatic marks skip
internal suspend fun UpdateChapter.markRead(chapters: List<Chapter>) {
    if (chapters.isEmpty()) return
    awaitAll(chapters.map { ChapterUpdate(it.id) { read = true } })
}

/**
 * Carries your progress between a linked page and your library work: opening the page marks it read up to your
 * progress, and reading on it marks your work. Only AniList and MyAnimeList are read and raised, and only ever raised.
 */
@Inject
@SingleIn(AppScope::class)
class LinkedReading(
    private val linkStore: LinkStore,
    private val trackerManager: TrackerManager,
    private val trackPreferences: TrackPreferences,
    private val getIncognitoState: GetIncognitoState,
    private val getTracks: GetTracks,
    private val upsertTrack: UpsertTrack,
    private val getChaptersByMangaId: GetChaptersByMangaId,
    private val getMangaWithChapters: GetMangaWithChapters,
    private val updateChapter: UpdateChapter,
) {

    private val trackerIds = setOf(trackerManager.aniList.id, trackerManager.myAnimeList.id)

    // Each call refreshes a tracker and then raises it, so two calls interleaving could lower it
    private val mutex = Mutex()

    /** Marks [page] read up to your progress and raises the trackers behind it. */
    suspend fun onPageOpened(page: Manga): OpeningOutcome = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (page.favorite || getIncognitoState.await(page.source)) return@withContext OpeningOutcome.Nothing
            // Also null while the links file is unread, so nothing is marked on a guess
            val work = linkStore.linkedWork(page) ?: return@withContext OpeningOutcome.Nothing

            val storedTracks = storedTracks(work.mangaId)
            val updatesTrackers = trackPreferences.autoUpdateTrack.get()
            val refreshedTracks = if (updatesTrackers) refreshAll(storedTracks) else null
            val trackerChapters = refreshedTracks?.map { it.track.last_chapter_read }
                ?: storedTracks.map { it.lastChapterRead }

            val progress = yourProgress(trackerChapters, getChaptersByMangaId.await(work.mangaId))
            val outcome = openingOutcome(progress, getChaptersByMangaId.await(page.id))
            if (outcome is OpeningOutcome.Mark) updateChapter.markRead(outcome.chapters)
            if (progress != null && refreshedTracks != null) {
                // Your progress counts your first read, so raising a reread to it would finish it
                val tracksNotRereading = refreshedTracks
                    .filter { it.track.status != it.tracker.getRereadingStatus() }
                raise(tracksNotRereading, progress)
            }
            outcome
        }
    }

    /** Marks your work read up to [chapter], finished on the linked [page], and raises its trackers to it. */
    suspend fun onChapterRead(page: Manga, chapter: Chapter) = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (page.favorite || !chapter.isRecognizedNumber) return@withContext
            val work = linkStore.linkedWork(page) ?: return@withContext

            val entryChapters = getChaptersByMangaId.await(work.mangaId)
            val chaptersToMark = chaptersReadUpTo(entryChapters, chapter.chapterNumber)
            updateChapter.markRead(chaptersToMark)
            if (trackPreferences.autoUpdateTrack.get()) {
                raise(refreshAll(storedTracks(work.mangaId)), chapter.chapterNumber)
            }
        }
    }

    /** Your saved progress on the library work [workId]: its stored AniList and MyAnimeList tracks and its entry. */
    fun savedProgress(workId: Long): Flow<Double?> {
        val trackerChapters = getTracks.subscribe(workId)
        val entryChapters = flow { emitAll(getMangaWithChapters.subscribe(workId)) }
        return combine(trackerChapters, entryChapters) { tracks, (_, chapters) ->
            val trackChapters = tracks.filter { it.trackerId in trackerIds }.map { it.lastChapterRead }
            yourProgress(trackChapters, chapters)
        }
            .distinctUntilChanged()
    }

    /** Marks [page] read up to [progress] as opening does, without asking the trackers or telling you anything. */
    suspend fun markUpTo(page: Manga, progress: Double) = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (page.favorite || getIncognitoState.await(page.source)) return@withContext
            val outcome = openingOutcome(progress, getChaptersByMangaId.await(page.id))
            if (outcome is OpeningOutcome.Mark) updateChapter.markRead(outcome.chapters)
        }
    }

    private suspend fun storedTracks(workId: Long): List<Track> {
        return getTracks.await(workId).filter { it.trackerId in trackerIds }
    }

    /**
     * [storedTracks] refreshed when the tracker answers and as last saved otherwise. Only called with automatic
     * updates on: a MyAnimeList refresh adds the work to your list when it's missing there.
     */
    private suspend fun refreshAll(storedTracks: List<Track>): List<WorkTrack> = coroutineScope {
        storedTracks
            .mapNotNull { storedTrack ->
                val tracker = trackerManager.get(storedTrack.trackerId) ?: return@mapNotNull null
                async { refresh(tracker, storedTrack.toDbTrack()) }
            }
            .awaitAll()
    }

    private suspend fun refresh(tracker: Tracker, storedTrack: DbTrack): WorkTrack {
        if (!tracker.isLoggedIn) return WorkTrack(tracker, storedTrack, isRefreshed = false)
        return try {
            val refreshedTrack = tracker.refresh(storedTrack)
            refreshedTrack.toDomainTrack()?.let { upsertTrack.await(it) }
            WorkTrack(tracker, refreshedTrack, isRefreshed = true)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            logcat(LogPriority.WARN, e) { "Couldn't refresh ${tracker.name}; using its saved progress" }
            WorkTrack(tracker, storedTrack, isRefreshed = false)
        }
    }

    /**
     * Raises the tracks behind [chapterNumber]; one that wasn't refreshed is left alone, as it could be lowered.
     * Trackers hold whole chapters, so a track at 57 isn't behind 57.5.
     */
    private suspend fun raise(workTracks: List<WorkTrack>, chapterNumber: Double) = coroutineScope {
        val wholeChapter = chapterNumber.toInt()
        workTracks
            .filter { it.isRefreshed && it.track.last_chapter_read.toInt() < wholeChapter }
            .forEach { workTrack -> launch { raise(workTrack, chapterNumber) } }
    }

    private suspend fun raise(workTrack: WorkTrack, chapterNumber: Double) {
        val track = workTrack.track
        try {
            track.last_chapter_read = chapterNumber
            // Trackers apply changes such as the status to this track; some return a search result
            val _ = workTrack.tracker.update(track, didReadChapter = true)
            track.toDomainTrack()?.let { upsertTrack.await(it) }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            // Not queued: your work is marked, so the next opening of the page raises it again
            logcat(LogPriority.WARN, e) { "Couldn't raise ${workTrack.tracker.name} to chapter $chapterNumber" }
        }
    }

    private class WorkTrack(val tracker: Tracker, val track: DbTrack, val isRefreshed: Boolean)
}
