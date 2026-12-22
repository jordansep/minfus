package minfus.linked

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.data.track.TrackerManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import logcat.LogPriority
import mihon.core.metro.AppCoroutineScope
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.category.interactor.GetCategories
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.chapter.model.ChapterUpdate
import tachiyomi.domain.chapter.repository.ChapterRepository
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.MangaUpdate
import tachiyomi.domain.manga.repository.MangaRepository
import tachiyomi.domain.track.model.Track
import tachiyomi.domain.track.repository.TrackRepository

/** What a merge changed, as it was before, to undo it. */
class MergeSnapshot(
    val kept: Manga,
    val merged: List<Manga>,
    val links: WorkLinks,
    val categoryIds: List<Long>,
    /** The kept entry's chapters the merge marks read or bookmarks. */
    val chapters: List<Chapter>,
    /** The AniList and MyAnimeList tracks of every entry. */
    val tracks: List<Track>,
)

/**
 * Merges library entries of one work into a single one, with the others as its linked pages. It uses the repositories
 * because it has to know when a step fails, which the interactors hide. Nothing is sent to the trackers.
 */
@Inject
@SingleIn(AppScope::class)
class MergeWorks(
    // A merge or an undo outlives the screen that asked for it, so it never stops halfway
    @AppCoroutineScope private val scope: CoroutineScope,
    private val linkStore: LinkStore,
    private val getCategories: GetCategories,
    private val mangaRepository: MangaRepository,
    private val chapterRepository: ChapterRepository,
    private val trackRepository: TrackRepository,
    trackerManager: TrackerManager,
) {

    private val trackerIds = setOf(trackerManager.aniList.id, trackerManager.myAnimeList.id)

    private val mutex = Mutex()

    /** How far the entry to keep goes and your progress, when it doesn't reach it and merging won't mark it read. */
    suspend fun shortfall(keptId: Long, mergedIds: List<Long>): OpeningOutcome.PageBehind? {
        return withContext(Dispatchers.IO) {
            val chaptersByEntry = chapterRepository.getChaptersByMangaIds(mergedIds + keptId)
            val tracks = trackerTracks(mergedIds + keptId)
            progressOutcome(keptId, chaptersByEntry, tracks) as? OpeningOutcome.PageBehind
        }
    }

    /**
     * Merges [mergedIds] into [keptId] and records that [leftOutPages] aren't the same work. Returns what [undo] needs,
     * or null when it couldn't merge, after putting back what had changed.
     */
    suspend fun merge(keptId: Long, mergedIds: List<Long>, leftOutPages: List<PageRef>): MergeSnapshot? {
        return scope.async(Dispatchers.IO) {
            mutex.withLock {
                var snapshot: MergeSnapshot? = null
                val isMerged = attempt("merge the entries") {
                    val chaptersByEntry = chapterRepository.getChaptersByMangaIds(mergedIds + keptId)
                    val tracks = trackerTracks(mergedIds + keptId)
                    val chapterUpdates = chapterUpdates(keptId, chaptersByEntry, tracks)
                    val updatedIds = chapterUpdates.map { it.id }.toSet()
                    val before = MergeSnapshot(
                        kept = mangaRepository.getMangaById(keptId),
                        merged = mergedIds.map { mangaRepository.getMangaById(it) },
                        links = linkStore.awaitLinks(),
                        categoryIds = categoryIds(keptId),
                        chapters = chaptersByEntry[keptId].orEmpty().filter { it.id in updatedIds },
                        tracks = tracks,
                    )
                    if (!mergeLinks(before, leftOutPages)) return@attempt false

                    snapshot = before
                    mergeDetails(before)
                    chapterRepository.updateAll(chapterUpdates)
                    moveTracks(before)
                    // Last, so an entry only leaves the library once everything it had is in the one that stays
                    mangaRepository.updateAll(before.merged.map { MangaUpdate(it.id) { favoriteAt = null } })
                }
                if (isMerged) return@withLock snapshot

                snapshot?.let { val _ = restore(it) }
                null
            }
        }
            .await()
    }

    /** Puts everything the merge changed back as it was, and returns whether all of it could be. */
    suspend fun undo(snapshot: MergeSnapshot): Boolean {
        return scope.async(Dispatchers.IO) { mutex.withLock { restore(snapshot) } }.await()
    }

    private suspend fun mergeLinks(before: MergeSnapshot, leftOutPages: List<PageRef>): Boolean {
        val keptPage = before.kept.toPageRef()
        val mergedPages = before.merged.map { LinkedPage(page = it.toPageRef(), title = it.title, work = keptPage) }
        return linkStore.changeOnceWritten { links ->
            leftOutPages.fold(links.merge(keptPage, mergedPages)) { mergedLinks, leftOutPage ->
                mergedLinks.refuseEachOther(listOf(keptPage, leftOutPage))
            }
        }
    }

    private suspend fun mergeDetails(before: MergeSnapshot) {
        val mergedCategoryIds = before.merged.flatMap { categoryIds(it.id) }
        mangaRepository.setMangaCategories(before.kept.id, (before.categoryIds + mergedCategoryIds).distinct())

        val mergedNotes = (listOf(before.kept) + before.merged)
            .map { it.notes.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .joinToString("\n\n")
        val areNotesSaved = mangaRepository.update(MangaUpdate(before.kept.id) { notes = mergedNotes })
        check(areNotesSaved) { "Couldn't save the notes" }
    }

    /** Marks the kept entry read up to your progress and bookmarks its chapters bookmarked on the others. */
    private fun chapterUpdates(
        keptId: Long,
        chaptersByEntry: Map<Long, List<Chapter>>,
        tracks: List<Track>,
    ): List<ChapterUpdate> {
        val outcome = progressOutcome(keptId, chaptersByEntry, tracks)
        val readIds = (outcome as? OpeningOutcome.Mark)?.chapters.orEmpty().map { it.id }.toSet()

        val bookmarkedNumbers = (chaptersByEntry - keptId).values
            .flatten()
            .filter { it.bookmark && it.isRecognizedNumber }
            .map { it.chapterNumber }
            .toSet()
        val bookmarkedIds = chaptersByEntry[keptId].orEmpty()
            .filter { !it.bookmark && it.chapterNumber in bookmarkedNumbers }
            .map { it.id }
            .toSet()

        return (readIds + bookmarkedIds).map { chapterId ->
            ChapterUpdate(chapterId) {
                if (chapterId in readIds) read = true
                if (chapterId in bookmarkedIds) bookmark = true
            }
        }
    }

    private fun progressOutcome(
        keptId: Long,
        chaptersByEntry: Map<Long, List<Chapter>>,
        tracks: List<Track>,
    ): OpeningOutcome {
        val progress = yourProgress(tracks.map { it.lastChapterRead }, chaptersByEntry.values.flatten())
        return openingOutcome(progress, chaptersByEntry[keptId].orEmpty())
    }

    /** Leaves each tracker's furthest track on the kept entry alone, so no later update can lower it. */
    private suspend fun moveTracks(before: MergeSnapshot) {
        val keptId = before.kept.id
        val furthestTracks = before.tracks
            .groupBy { it.trackerId }
            .values
            .map { tracks -> tracks.maxWith(compareBy({ it.lastChapterRead }, { it.mangaId == keptId })) }
        trackRepository.upsertAll(furthestTracks.map { it.copy(mangaId = keptId) })
        before.tracks
            .filter { it.mangaId != keptId }
            .forEach { trackRepository.delete(it.mangaId, it.trackerId) }
    }

    /** Each step runs even if another fails, the library first: an entry is never left out of it by a later failure. */
    private suspend fun restore(before: MergeSnapshot): Boolean {
        val keptId = before.kept.id
        val restoredSteps = listOf(
            attempt("restore the library") {
                val mergedUpdates = before.merged.map { manga ->
                    MangaUpdate(manga.id) { favoriteAt = manga.favoriteAt }
                }
                val keptUpdate = MangaUpdate(keptId) { notes = before.kept.notes }
                mangaRepository.updateAll(mergedUpdates + keptUpdate)
            },
            attempt("restore the categories") {
                mangaRepository.setMangaCategories(keptId, before.categoryIds)
                true
            },
            attempt("restore the chapters") {
                val chapterUpdates = before.chapters.map { chapter ->
                    ChapterUpdate(chapter.id) {
                        read = chapter.read
                        bookmark = chapter.bookmark
                    }
                }
                chapterRepository.updateAll(chapterUpdates)
                true
            },
            attempt("restore the tracks") {
                trackRepository.upsertAll(before.tracks)
                val keptTrackerIds = before.tracks.filter { it.mangaId == keptId }.map { it.trackerId }.toSet()
                val addedTrackerIds = before.tracks.map { it.trackerId }.toSet() - keptTrackerIds
                addedTrackerIds.forEach { trackRepository.delete(keptId, it) }
                true
            },
            attempt("restore the links") {
                val works = (before.merged + before.kept).map { it.toPageRef() }.toSet()
                linkStore.changeOnceWritten { it.restore(before.links, works) }
            },
        )
        return restoredSteps.all { it }
    }

    private suspend fun attempt(description: String, step: suspend () -> Boolean): Boolean {
        return try {
            step()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            logcat(LogPriority.ERROR, e) { "Couldn't $description" }
            false
        }
    }

    private suspend fun trackerTracks(mangaIds: List<Long>): List<Track> {
        return trackRepository.getTracksByMangaIds(mangaIds).values
            .flatten()
            .filter { it.trackerId in trackerIds }
    }

    private suspend fun categoryIds(mangaId: Long): List<Long> {
        return getCategories.await(mangaId).filterNot { it.isSystemCategory }.map { it.id }
    }
}
