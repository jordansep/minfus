package minfus.linked

import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.data.track.anilist.Anilist
import eu.kanade.tachiyomi.data.track.myanimelist.MyAnimeList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import tachiyomi.domain.track.interactor.GetTracksPerManga
import tachiyomi.domain.track.model.Track

/** What the dot on a library cover says about the work. */
enum class CoverStatus {
    /** Finished, and you've read all of it. */
    Finished,
    OnHiatus,
    Cancelled,
}

/** Keeps the cover status of your works up to date with their tracks and your saved lists, requesting nothing. */
@Inject
class CoverStatuses(
    private val getTracksPerManga: GetTracksPerManga,
    private val trackerListStore: TrackerListStore,
) {

    /** The cover status of every work that has one, by manga id. */
    fun subscribe(): Flow<Map<Long, CoverStatus>> {
        return combine(getTracksPerManga.subscribe(), trackerListStore.listedStatuses) { tracksPerManga, statuses ->
            buildMap {
                tracksPerManga.forEach { (mangaId, tracks) ->
                    coverStatusOf(tracks, statuses)?.let { put(mangaId, it) }
                }
            }
        }
            .flowOn(Dispatchers.Default)
    }
}

/** The cover status of the library work with these [tracks], or null when its cover has no dot. */
fun coverStatusOf(tracks: List<Track>, listedStatuses: ListedStatuses): CoverStatus? {
    val remoteIds = tracks.associate { it.trackerId to it.remoteId }
    val trackerStatus = listedStatuses.ofLibraryWork(remoteIds) as? TrackerStatus.Agreed ?: return null
    return when (trackerStatus.status) {
        PublicationStatus.OnHiatus -> CoverStatus.OnHiatus
        PublicationStatus.Cancelled -> CoverStatus.Cancelled
        PublicationStatus.Finished -> {
            val isRead = listOf(Anilist.ID, MyAnimeList.ID).any { trackerId ->
                val ownTrack = tracks.find { it.trackerId == trackerId }
                isReadOnTracker(ownTrack, listedStatuses.worksOn(trackerId, remoteIds))
            }
            CoverStatus.Finished.takeIf { isRead }
        }
        PublicationStatus.Ongoing, PublicationStatus.Upcoming -> null
    }
}

/**
 * Whether you've read the whole work on one tracker, where your list has it as [listedWorks]. Your progress comes from
 * [ownTrack] when the work is tracked there, since it changes as you read and the list only when it's requested.
 */
private fun isReadOnTracker(ownTrack: Track?, listedWorks: List<ListedWork>): Boolean {
    if (listedWorks.isEmpty()) return false
    return listedWorks.all { listedWork ->
        val listedTotal = listedWork.track.totalChapters
        if (ownTrack == null) {
            listedWork.track.isReadUpTo(listedTotal)
        } else {
            ownTrack.isReadUpTo(if (listedTotal > 0) listedTotal else ownTrack.totalChapters)
        }
    }
}

/** Rereading counts as read, since the tracker starts counting your chapters again. A [total] of 0 is unknown. */
private fun Track.isReadUpTo(total: Long): Boolean = isRereading() || (total > 0 && lastChapterRead >= total)
