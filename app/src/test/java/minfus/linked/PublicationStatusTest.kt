package minfus.linked

import eu.kanade.tachiyomi.data.track.anilist.Anilist
import eu.kanade.tachiyomi.data.track.myanimelist.MyAnimeList
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.MangaTracker
import kotlin.time.Instant

class PublicationStatusTest {

    private val workPage = PageRef(sourceId = 1, url = "/work")
    private val page = Manga.create().copy(source = 2, url = "/page", title = "Solo Leveling")
    private val savedWork = page.copy(
        source = workPage.sourceId,
        url = workPage.url,
        favoriteAt = Instant.fromEpochSeconds(1),
    )

    private val ongoing = TrackerStatus.Agreed(PublicationStatus.Ongoing)
    private val onHiatus = TrackerStatus.Agreed(PublicationStatus.OnHiatus)
    private val differing = TrackerStatus.Differing(
        aniList = PublicationStatus.OnHiatus,
        myAnimeList = PublicationStatus.Ongoing,
    )

    private val hiatusOnAniList =
        aniListWork(1, "Solo Leveling", myAnimeListId = 5, publicationStatus = PublicationStatus.OnHiatus)
    private val ongoingOnMyAnimeList =
        myAnimeListWork(5, "Solo Leveling", publicationStatus = PublicationStatus.Ongoing)

    private fun libraryWork(vararg remoteIds: Pair<Long, Long>) = TitleEntry(
        mangaId = 10,
        page = workPage,
        title = "Solo Leveling",
        titles = listOf("Solo Leveling"),
        chapter = null,
        remoteIds = remoteIds.toMap(),
        savedAt = Manga.UNKNOWN_FAVORITE_AT,
    )

    private fun statusOf(
        manga: Manga,
        vararg listedWorks: ListedWork,
        library: List<TitleEntry> = emptyList(),
        links: WorkLinks = WorkLinks.EMPTY,
    ): TrackerStatus? {
        val works = listedWorks.toList()
        return trackerStatusOf(manga, matcherOf(library, joinLists(works)), links, ListedStatuses(works))
    }

    @Test
    fun `trackers that agree give one status`() {
        statusOf(
            savedWork,
            hiatusOnAniList,
            myAnimeListWork(5, "Solo Leveling", publicationStatus = PublicationStatus.OnHiatus),
            library = listOf(libraryWork(Anilist.ID to 1L)),
        ) shouldBe onHiatus
    }

    @Test
    fun `a work tracked on one site also gets the status of the work joined with it`() {
        val listedWorks = arrayOf(hiatusOnAniList, ongoingOnMyAnimeList)

        statusOf(savedWork, *listedWorks, library = listOf(libraryWork(Anilist.ID to 1L))) shouldBe differing
        statusOf(savedWork, *listedWorks, library = listOf(libraryWork(MyAnimeList.ID to 5L))) shouldBe differing
    }

    @Test
    fun `a work tracked on both gets both statuses though the lists don't join them`() {
        statusOf(
            savedWork,
            aniListWork(1, "Solo Leveling", publicationStatus = PublicationStatus.OnHiatus),
            ongoingOnMyAnimeList,
            library = listOf(libraryWork(Anilist.ID to 1L, MyAnimeList.ID to 5L)),
        ) shouldBe differing
    }

    @Test
    fun `the status of a tracker is that of the work tracked there, not of the one joined`() {
        val library = listOf(libraryWork(Anilist.ID to 1L, MyAnimeList.ID to 9L))
        val trackedWork = myAnimeListWork(9, "Another", publicationStatus = PublicationStatus.OnHiatus)

        statusOf(savedWork, hiatusOnAniList, ongoingOnMyAnimeList, trackedWork, library = library) shouldBe onHiatus
        // Off your list, it gives nothing
        statusOf(savedWork, hiatusOnAniList, ongoingOnMyAnimeList, library = library) shouldBe onHiatus
    }

    @Test
    fun `when only one tracker gives a status it's the one shown`() {
        val library = listOf(libraryWork(Anilist.ID to 1L, MyAnimeList.ID to 5L))

        statusOf(savedWork, ongoingOnMyAnimeList, library = library) shouldBe ongoing
        statusOf(
            savedWork,
            aniListWork(1, "Solo Leveling", publicationStatus = null),
            ongoingOnMyAnimeList,
            library = library,
        ) shouldBe ongoing
    }

    @Test
    fun `a saved work off your lists or without tracks has no status, even with its title on a list`() {
        statusOf(savedWork, hiatusOnAniList, library = listOf(libraryWork(Anilist.ID to 2L))) shouldBe null
        statusOf(savedWork, hiatusOnAniList, library = listOf(libraryWork())) shouldBe null
        statusOf(savedWork, library = listOf(libraryWork())) shouldBe null
    }

    @Test
    fun `paused works and novels count for your library`() {
        val library = listOf(libraryWork(Anilist.ID to 1L))
        val paused = hiatusOnAniList.copy(track = hiatusOnAniList.track.copy(status = Anilist.ON_HOLD))
        val novel = hiatusOnAniList.copy(format = WorkFormat.Novel)
        val novelOnMyAnimeList = ongoingOnMyAnimeList.copy(format = WorkFormat.Novel)

        statusOf(savedWork, paused, library = library) shouldBe onHiatus
        statusOf(savedWork, novel, library = library) shouldBe onHiatus
        statusOf(savedWork, novel, novelOnMyAnimeList, library = library) shouldBe differing
    }

    @Test
    fun `several works joined to yours give a status only if they agree`() {
        val library = listOf(libraryWork(MyAnimeList.ID to 5L))
        val sameStatus = aniListWork(2, "Colored", myAnimeListId = 5, publicationStatus = PublicationStatus.OnHiatus)
        val otherStatus = sameStatus.copy(publicationStatus = PublicationStatus.Finished)

        statusOf(savedWork, hiatusOnAniList, sameStatus, library = library) shouldBe onHiatus
        statusOf(savedWork, hiatusOnAniList, otherStatus, library = library) shouldBe null
    }

    @Test
    fun `a linked page has the status of its work, whatever its title`() {
        val linkedPage = page.copy(title = "Na Honjaman Level Up")

        statusOf(
            linkedPage,
            hiatusOnAniList,
            library = listOf(libraryWork(Anilist.ID to 1L)),
            links = WorkLinks.EMPTY.link(linkedPage.toPageRef(), linkedPage.title, workPage),
        ) shouldBe onHiatus
    }

    @Test
    fun `an unsaved page with a firm match has the status of both lists, even paused on one`() {
        val paused = hiatusOnAniList.copy(track = hiatusOnAniList.track.copy(status = Anilist.ON_HOLD))

        statusOf(page, hiatusOnAniList) shouldBe onHiatus
        statusOf(page, paused, ongoingOnMyAnimeList) shouldBe differing
    }

    @Test
    fun `a page that says it's another work has no status`() {
        val listedWork = hiatusOnAniList.copy(authors = listOf("Chugong"))

        statusOf(page.copy(trackers = mapOf(MangaTracker.AniList to "2")), listedWork) shouldBe null
        statusOf(page.copy(author = "Someone Else", altTitles = listOf("Another")), listedWork) shouldBe null
        statusOf(page.copy(author = "Chugong"), listedWork) shouldBe onHiatus
        statusOf(page, listedWork) shouldBe onHiatus
    }

    @Test
    fun `an unsure match has no status`() {
        val similarWork = aniListWork(1, "Solo Leveling Side", publicationStatus = PublicationStatus.OnHiatus)
        statusOf(page.copy(title = "Solo Leveling Side Story"), similarWork) shouldBe null
        statusOf(page, hiatusOnAniList, aniListWork(2, "Solo Leveling")) shouldBe null
        // Unsure for your library too, until you answer whether it's your work
        statusOf(
            page.copy(title = "The Solo Leveling Story Official"),
            hiatusOnAniList,
            library = listOf(libraryWork(Anilist.ID to 1L).copy(titles = listOf("The Solo Leveling Story"))),
        ) shouldBe null
    }

    @Test
    fun `a refused page only has the status of another work of your lists`() {
        val library = listOf(libraryWork(Anilist.ID to 1L))
        val links = WorkLinks.EMPTY.refuse(page.toPageRef(), workPage)
        val otherWork = aniListWork(2, "Solo Leveling", publicationStatus = PublicationStatus.Ongoing)

        statusOf(page, hiatusOnAniList, library = library, links = links) shouldBe null
        statusOf(page, hiatusOnAniList, otherWork, library = library, links = links) shouldBe ongoing
    }
}
