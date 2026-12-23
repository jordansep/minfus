package minfus.linked

import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.data.track.TrackerManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import logcat.LogPriority
import mihon.core.metro.AppCoroutineScope
import mihon.domain.source.interactor.UpdateMangaFromRemote
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.chapter.model.NoChaptersException
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.track.interactor.DeleteTrack
import tachiyomi.domain.track.interactor.UpsertTrack
import tachiyomi.domain.track.model.Track
import kotlin.time.Duration.Companion.seconds

/** How long adding waits for a page before it counts as not answering. */
val PAGE_TIMEOUT = 10.seconds

private val TRACKER_TIMEOUT = 10.seconds

/** The work of your lists a page is saved as, to link once the page is in the library. */
data class ListLink(val work: FollowedWork, val hasFetchedChapters: Boolean)

/** A page that answered with its details, and with its chapters too unless it listed none. */
data class FetchedPage(val manga: Manga, val hasChapters: Boolean)

/** A page about to be saved as a work of your lists, and whether to ask first if it's that work. */
data class ListedAddition(val page: Manga, val link: ListLink, val needsConfirmation: Boolean)

/**
 * Saves a page as a work of your lists: tracked where you follow it and read up to your progress. It only reads your
 * lists: binding, updating or refreshing a tracker here could write to them.
 */
@Inject
class AddListedWork(
    @AppCoroutineScope private val scope: CoroutineScope,
    private val titleIndex: TitleIndex,
    private val linkStore: LinkStore,
    private val pendingPages: PendingPages,
    private val updateMangaFromRemote: UpdateMangaFromRemote,
    private val trackerManager: TrackerManager,
    private val getManga: GetManga,
    private val upsertTrack: UpsertTrack,
    private val deleteTrack: DeleteTrack,
) {

    /** The work of your lists [manga] is marked as, or null when it has another mark or none. */
    suspend fun match(manga: Manga): TitleMatch.Followed? {
        val links = linkStore.awaitLinks()
        return recognize(titleIndex.matcher.value, links, manga.toPageRef(), manga.title) as? TitleMatch.Followed
    }

    /** [manga] with the details and chapters its page has now, or null when the page doesn't answer in time. */
    suspend fun fetchPage(manga: Manga): FetchedPage? {
        // Apart, since a source that can't be cancelled would otherwise hold the timeout until it's done
        val fetch = scope.async {
            updateMangaFromRemote(manga, updateDetails = true, updateChapters = true).fold(
                onSuccess = { FetchedPage(it.manga, hasChapters = true) },
                onFailure = { error ->
                    // The details are saved before the chapters turn out to be missing
                    val storedManga = if (error is NoChaptersException) getManga.await(manga.id) else null
                    storedManga?.let { FetchedPage(it, hasChapters = false) }
                },
            )
        }
        return try {
            withTimeoutOrNull(PAGE_TIMEOUT) { fetch.await() }
        } catch (e: CancellationException) {
            fetch.cancel()
            throw e
        }
    }

    /** What saving [manga] as [match] takes, given the [fetchedPage], null when the page didn't answer. */
    fun prepare(manga: Manga, match: TitleMatch.Followed, fetchedPage: FetchedPage?): ListedAddition {
        val isPageOfAnother = fetchedPage != null && isAnotherWork(fetchedPage.manga, manga.title, match.work)
        return ListedAddition(
            page = fetchedPage?.manga ?: manga,
            link = ListLink(match.work, hasFetchedChapters = fetchedPage?.hasChapters == true),
            needsConfirmation = !match.isFirm || isPageOfAnother,
        )
    }

    /** Tracks [manga], already in the library, where you follow the work, and marks it read up to your progress. */
    suspend fun link(manga: Manga, link: ListLink) = withContext(Dispatchers.IO) {
        val currentTracks = coroutineScope {
            link.work.activeTracks
                .map { track -> async { currentTrack(track) } }
                .awaitAll()
                .filterNotNull()
        }
        // Left from an earlier time in the library, they would count towards your chapter and be updated as you read
        val droppedTrackerIds =
            link.work.listedWorks.map { it.track.trackerId } - currentTracks.map { it.trackerId }.toSet()
        droppedTrackerIds.forEach { trackerId -> deleteTrack.await(manga.id, trackerId) }
        upsertTrack.awaitAll(currentTracks.map { it.copy(mangaId = manga.id) })
        pendingPages.onAdded(manga, link.hasFetchedChapters)
    }

    /**
     * [track] as your list has it now, or as last saved when the tracker doesn't answer. Null when you paused the work
     * or took it off the list since, as tracking it would put it back on your next chapter.
     */
    private suspend fun currentTrack(track: Track): Track? {
        val tracker = trackerManager.get(track.trackerId) as ListTracker
        if (!tracker.isLoggedIn) return track

        val answer = try {
            withTimeoutOrNull(TRACKER_TIMEOUT) { Result.success(tracker.findListedTrack(track)) }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            logcat(LogPriority.WARN, e) { "Couldn't read ${tracker.name}; using the saved list" }
            null
        }
        if (answer == null) return track
        return answer.getOrThrow()?.takeUnless { it.isPaused() }
    }
}
