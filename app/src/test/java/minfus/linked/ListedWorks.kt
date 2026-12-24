package minfus.linked

import eu.kanade.tachiyomi.data.track.anilist.Anilist
import eu.kanade.tachiyomi.data.track.myanimelist.MyAnimeList
import tachiyomi.domain.track.model.Track

/** A work of an AniList list. */
fun aniListWork(
    id: Long,
    vararg titles: String,
    chapter: Double = 0.0,
    totalChapters: Long = 0,
    status: Long = Anilist.READING,
    myAnimeListId: Long? = null,
    originalTitle: String? = null,
    authors: List<String> = emptyList(),
    startYear: Int? = null,
    format: WorkFormat = WorkFormat.Series,
    publicationStatus: PublicationStatus? = null,
) = ListedWork(
    track = track(Anilist.ID, id, titles.first(), chapter, totalChapters, status),
    reportedMyAnimeListId = myAnimeListId,
    titles = titles.toList(),
    originalTitle = originalTitle,
    authors = authors,
    startYear = startYear,
    format = format,
    publicationStatus = publicationStatus,
)

/** A work of a MyAnimeList list. */
fun myAnimeListWork(
    id: Long,
    vararg titles: String,
    chapter: Double = 0.0,
    totalChapters: Long = 0,
    status: Long = MyAnimeList.READING,
    originalTitle: String? = null,
    authors: List<String> = emptyList(),
    startYear: Int? = null,
    format: WorkFormat = WorkFormat.Series,
    publicationStatus: PublicationStatus? = null,
) = ListedWork(
    track = track(MyAnimeList.ID, id, titles.first(), chapter, totalChapters, status),
    reportedMyAnimeListId = null,
    titles = titles.toList(),
    originalTitle = originalTitle,
    authors = authors,
    startYear = startYear,
    format = format,
    publicationStatus = publicationStatus,
)

private fun track(
    trackerId: Long,
    remoteId: Long,
    title: String,
    chapter: Double,
    totalChapters: Long,
    status: Long,
) = Track(
    id = -1,
    mangaId = 0,
    trackerId = trackerId,
    remoteId = remoteId,
    libraryId = null,
    title = title,
    lastChapterRead = chapter,
    totalChapters = totalChapters,
    status = status,
    score = 0.0,
    remoteUrl = "",
    startDate = null,
    finishDate = null,
    private = false,
)
