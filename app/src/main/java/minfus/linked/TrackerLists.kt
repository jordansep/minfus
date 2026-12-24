package minfus.linked

import eu.kanade.tachiyomi.data.track.Tracker
import eu.kanade.tachiyomi.data.track.anilist.Anilist
import eu.kanade.tachiyomi.data.track.myanimelist.MyAnimeList
import kotlinx.serialization.Serializable
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.MangaTracker
import tachiyomi.domain.track.model.Track

private val NAME_SEPARATORS = Regex("[,;/&|()、，]")

/** A tracker whose list Minfus reads to recognise the works you follow. Nothing here writes to the list. */
interface ListTracker : Tracker {

    /** Every work in your list. Throws unless the whole list arrives. */
    suspend fun getListedWorks(): List<ListedWork>

    /** [track] as your list has it now, or null when it's no longer there. Throws when the tracker doesn't answer. */
    suspend fun findListedTrack(track: Track): Track?
}

enum class WorkFormat { Series, OneShot, Novel }

/** Whether the original work is still being published, in the words both trackers share. */
enum class PublicationStatus { Ongoing, OnHiatus, Finished, Cancelled, Upcoming }

/** A work in your list on one tracker. Its [track] belongs to no manga until the work is saved. */
@Serializable
data class ListedWork(
    val track: Track,
    /** The work's MyAnimeList id as AniList reports it. */
    val reportedMyAnimeListId: Long?,
    val titles: List<String>,
    val originalTitle: String?,
    val authors: List<String>,
    val startYear: Int?,
    val format: WorkFormat,
    /** Null when the tracker gives none or an unknown one, and in lists saved before it was read. */
    val publicationStatus: PublicationStatus? = null,
)

fun Track.isPaused(): Boolean = when (trackerId) {
    Anilist.ID -> status == Anilist.ON_HOLD
    MyAnimeList.ID -> status == MyAnimeList.ON_HOLD
    else -> false
}

fun Track.isRereading(): Boolean = when (trackerId) {
    Anilist.ID -> status == Anilist.REREADING
    MyAnimeList.ID -> status == MyAnimeList.REREADING
    else -> false
}

/** A work you follow, with its place in each list that has it. */
data class FollowedWork(val listedWorks: List<ListedWork>) {

    /** The tracks that count: a list where the work is paused gives neither its mark nor your chapter. */
    val activeTracks: List<Track> = listedWorks.map { it.track }.filterNot { it.isPaused() }

    val title: String = (activeTracks.firstOrNull() ?: listedWorks.first().track).title

    val titles: Set<String> = listedWorks.flatMapTo(mutableSetOf()) { it.titles }

    val chapter: Double? = furthestChapter(activeTracks.map { it.lastChapterRead })

    /** The work's ids by tracker, including a MyAnimeList id only AniList reports. */
    val remoteIds: Map<Long, Long> = buildMap {
        listedWorks.forEach { listedWork ->
            listedWork.reportedMyAnimeListId?.let { put(MyAnimeList.ID, it) }
        }
        listedWorks.forEach { put(it.track.trackerId, it.track.remoteId) }
    }
}

/** Joins the works of your AniList and MyAnimeList lists that are surely the same. Novels are left out. */
fun joinLists(listedWorks: List<ListedWork>): List<FollowedWork> {
    return joinSameWorks(listedWorks.filterNot { it.format == WorkFormat.Novel })
}

/** Joins the works of your AniList and MyAnimeList lists that are surely the same, novels included. */
fun joinSameWorks(listedWorks: List<ListedWork>): List<FollowedWork> {
    val (aniListWorks, myAnimeListWorks) = listedWorks.partition { it.track.trackerId == Anilist.ID }

    val myAnimeListWorksById = myAnimeListWorks.associateBy { it.track.remoteId }
    val pairsById = aniListWorks
        .mapNotNull { work -> myAnimeListWorksById[work.reportedMyAnimeListId]?.let { work to it } }
        .distinctBy { (_, myAnimeListWork) -> myAnimeListWork }

    val worksJoinedById = pairsById.map { (_, myAnimeListWork) -> myAnimeListWork }.toSet()
    val worksLeftByTitle = (myAnimeListWorks - worksJoinedById)
        .flatMap { work -> titleKeys(work.titles).map { it to work } }
        .groupBy(keySelector = { it.first }, valueTransform = { it.second })
    val confirmedPairs = aniListWorks
        .filter { it.reportedMyAnimeListId == null }
        .flatMap { work ->
            titleKeys(work.titles)
                .flatMap { worksLeftByTitle[it].orEmpty() }
                .distinct()
                .filter { isSameWork(work, it) }
                .map { work to it }
        }
    // With several candidates on either side nothing tells which one is the work
    val aniListCounts = confirmedPairs.groupingBy { it.first }.eachCount()
    val myAnimeListCounts = confirmedPairs.groupingBy { it.second }.eachCount()
    val pairsByTitle = confirmedPairs.filter { (aniListWork, myAnimeListWork) ->
        aniListCounts[aniListWork] == 1 && myAnimeListCounts[myAnimeListWork] == 1
    }

    val pairs = (pairsById + pairsByTitle).toMap()
    val joinedMyAnimeListWorks = pairs.values.toSet()
    return aniListWorks.map { FollowedWork(listOfNotNull(it, pairs[it])) } +
        (myAnimeListWorks - joinedMyAnimeListWorks).map { FollowedWork(listOf(it)) }
}

/** Whether two works sharing a title are the same, when AniList doesn't report the MyAnimeList id. */
private fun isSameWork(work: ListedWork, otherWork: ListedWork): Boolean {
    if (work.format != otherWork.format) return false

    val sharesAuthor = nameKeys(work.authors).any { it in nameKeys(otherWork.authors) }
    val originalTitleKey = work.originalTitle?.let(::normalizeTitle).orEmpty()
    val sharesOriginalTitle = originalTitleKey.isNotEmpty() &&
        originalTitleKey == otherWork.originalTitle?.let(::normalizeTitle)
    val sharesStartYear = work.startYear != null && work.startYear == otherWork.startYear
    return sharesAuthor || (sharesOriginalTitle && sharesStartYear)
}

/** The works known by each tracker id and the work's id there. */
fun worksByRemoteId(followedWorks: List<FollowedWork>): Map<Pair<Long, Long>, List<FollowedWork>> {
    return followedWorks
        .flatMap { work -> work.remoteIds.map { remoteId -> remoteId.toPair() to work } }
        .groupBy(keySelector = { it.first }, valueTransform = { it.second })
}

/**
 * Matches titles against your library and your lists. A followed work that is in the library, by any of its ids, lends
 * its titles to its entry instead of being marked on its own.
 */
fun matcherOf(entries: List<TitleEntry>, followedWorks: List<FollowedWork>): TitleMatcher {
    val worksByRemoteId = worksByRemoteId(followedWorks)
    val worksInLibrary = mutableSetOf<FollowedWork>()
    val entriesWithListTitles = entries.map { entry ->
        val worksOfEntry = entry.remoteIds.flatMap { worksByRemoteId[it.toPair()].orEmpty() }
        worksInLibrary += worksOfEntry
        entry.copy(titles = entry.titles + worksOfEntry.flatMap { it.titles })
    }
    val worksToMark = followedWorks.filter { it.activeTracks.isNotEmpty() && it !in worksInLibrary }
    return TitleMatcher(entriesWithListTitles, worksToMark)
}

/**
 * Whether what [page] reports says it isn't [work], which its [matchedTitle] matched. A tracker id decides alone;
 * without one, an author or another title in common is enough, and so is reporting neither.
 */
fun isAnotherWork(page: Manga, matchedTitle: String, work: FollowedWork): Boolean {
    val reportedIds = mapOf(
        Anilist.ID to page.trackers[MangaTracker.AniList]?.toLongOrNull(),
        MyAnimeList.ID to page.trackers[MangaTracker.MyAnimeList]?.toLongOrNull(),
    )
    val idMatches = work.remoteIds.mapNotNull { (trackerId, remoteId) -> reportedIds[trackerId]?.equals(remoteId) }
    if (idMatches.isNotEmpty()) return false in idMatches

    val reportedAuthors = listOfNotNull(page.author, page.artist)
    // Also whole, since a single name can hold a comma, as in "Oda, Eiichiro"
    val pageAuthors = nameKeys(reportedAuthors + reportedAuthors.flatMap { it.split(NAME_SEPARATORS) })
    val otherPageTitles = titleKeys(page.altTitles) - titleKeys(listOf(matchedTitle, page.title))
    if (pageAuthors.isEmpty() && otherPageTitles.isEmpty()) return false

    val sharesAuthor = nameKeys(work.listedWorks.flatMap { it.authors }).any { it in pageAuthors }
    val sharesOtherTitle = titleKeys(work.titles).any { it in otherPageTitles }
    return !sharesAuthor && !sharesOtherTitle
}

private fun titleKeys(titles: Collection<String>): Set<String> {
    return titles.map(::normalizeTitle).filterTo(mutableSetOf()) { it.isNotEmpty() }
}

/** Each name as the set of its words, since trackers and extensions disagree on whether the surname goes first. */
private fun nameKeys(names: Collection<String>): Set<Set<String>> {
    return titleKeys(names).mapTo(mutableSetOf()) { it.split(' ').toSet() }
}
