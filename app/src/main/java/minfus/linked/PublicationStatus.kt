package minfus.linked

import eu.kanade.tachiyomi.data.track.anilist.Anilist
import eu.kanade.tachiyomi.data.track.myanimelist.MyAnimeList
import tachiyomi.domain.manga.model.Manga

/** What AniList and MyAnimeList say about a work's publication. */
sealed interface TrackerStatus {

    /** Both give this status, or only one of them gives any. */
    data class Agreed(val status: PublicationStatus) : TrackerStatus

    data class Differing(val aniList: PublicationStatus, val myAnimeList: PublicationStatus) : TrackerStatus
}

/** Finds the publication status of any work in your lists. Building it goes over the whole lists. */
class ListedStatuses(listedWorks: List<ListedWork>) {

    private val listedWorksById = listedWorks.associateBy { it.track.trackerId to it.track.remoteId }

    private val joinedWorksById = worksByRemoteId(joinSameWorks(listedWorks))

    /** The status of a library work, given its [remoteIds] by tracker. */
    fun ofLibraryWork(remoteIds: Map<Long, Long>): TrackerStatus? = trackerStatusOf(
        aniList = statusOn(Anilist.ID, remoteIds),
        myAnimeList = statusOn(MyAnimeList.ID, remoteIds),
    )

    private fun statusOn(trackerId: Long, remoteIds: Map<Long, Long>): PublicationStatus? {
        // With several works joined to this one, nothing tells which status is right unless they agree
        return worksOn(trackerId, remoteIds)
            .mapNotNull { it.publicationStatus }
            .distinct()
            .singleOrNull()
    }

    /**
     * What your list on one tracker has for the library work with these [remoteIds]: the work it's tracked as there, or
     * those joined with it when it isn't tracked there.
     */
    fun worksOn(trackerId: Long, remoteIds: Map<Long, Long>): List<ListedWork> {
        val trackedId = remoteIds[trackerId]
        if (trackedId != null) return listOfNotNull(listedWorksById[trackerId to trackedId])

        return remoteIds
            .flatMap { joinedWorksById[it.toPair()].orEmpty() }
            .flatMap { it.listedWorks }
            .filter { it.track.trackerId == trackerId }
    }

    companion object {
        val EMPTY = ListedStatuses(emptyList())
    }
}

/**
 * What the trackers say about the work [page] is: yours, the one it's linked to, or a firm match of your lists. Null
 * when they say nothing or it isn't sure which work it is.
 */
fun trackerStatusOf(
    page: Manga,
    matcher: TitleMatcher,
    links: WorkLinks,
    listedStatuses: ListedStatuses,
): TrackerStatus? {
    val pageRef = page.toPageRef()
    if (page.favorite) return matcher.entry(pageRef)?.let { listedStatuses.ofLibraryWork(it.remoteIds) }

    val linkedWork = linkedWorkOf(matcher, links, pageRef)
    if (linkedWork != null) return listedStatuses.ofLibraryWork(linkedWork.remoteIds)

    val match = recognize(matcher, links, pageRef, page.title) as? TitleMatch.Followed ?: return null
    if (!match.isFirm || isAnotherWork(page, page.title, match.work)) return null
    return trackerStatusOf(
        aniList = match.work.statusOn(Anilist.ID),
        myAnimeList = match.work.statusOn(MyAnimeList.ID),
    )
}

private fun FollowedWork.statusOn(trackerId: Long): PublicationStatus? {
    return listedWorks.firstOrNull { it.track.trackerId == trackerId }?.publicationStatus
}

private fun trackerStatusOf(aniList: PublicationStatus?, myAnimeList: PublicationStatus?): TrackerStatus? {
    if (aniList != null && myAnimeList != null && aniList != myAnimeList) {
        return TrackerStatus.Differing(aniList, myAnimeList)
    }
    return (aniList ?: myAnimeList)?.let { TrackerStatus.Agreed(it) }
}
