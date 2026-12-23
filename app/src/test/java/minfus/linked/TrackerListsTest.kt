package minfus.linked

import eu.kanade.tachiyomi.data.track.anilist.Anilist
import eu.kanade.tachiyomi.data.track.myanimelist.MyAnimeList
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Test
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.MangaTracker

class TrackerListsTest {

    private val page = PageRef(sourceId = 2, url = "/page")

    private fun entry(vararg titles: String, remoteIds: Map<Long, Long> = emptyMap()) = TitleEntry(
        mangaId = 10,
        page = PageRef(sourceId = 1, url = "/work"),
        title = titles.first(),
        titles = titles.toList(),
        chapter = 30.0,
        remoteIds = remoteIds,
        savedAt = Manga.UNKNOWN_FAVORITE_AT,
    )

    /** The mark of a page titled [title], and the trackers and chapter it shows when it's a firm one of your lists. */
    private fun mark(
        title: String,
        vararg listedWorks: ListedWork,
        library: List<TitleEntry> = emptyList(),
        links: WorkLinks = WorkLinks.EMPTY,
    ): TitleMatch? = recognize(matcherOf(library, joinLists(listedWorks.toList())), links, page, title)

    private fun TitleMatch?.firmTrackersAndChapter(): Pair<List<Long>, Double?> {
        val match = shouldBeInstanceOf<TitleMatch.Followed>()
        match.isFirm shouldBe true
        return match.work.activeTracks.map { it.trackerId } to match.work.chapter
    }

    private fun TitleMatch?.shouldBeDoubtful() {
        shouldBeInstanceOf<TitleMatch.Followed>().isFirm shouldBe false
    }

    @Test
    fun `a work only on AniList gets its logo and your chapter`() {
        mark("Solo Leveling!", aniListWork(1, "Solo Leveling", chapter = 57.0))
            .firmTrackersAndChapter() shouldBe (listOf(Anilist.ID) to 57.0)
    }

    @Test
    fun `a planned work without progress gets the logo alone`() {
        mark("Solo Leveling", myAnimeListWork(1, "Solo Leveling", status = MyAnimeList.PLAN_TO_READ))
            .firmTrackersAndChapter() shouldBe (listOf(MyAnimeList.ID) to null)
    }

    @Test
    fun `every status is marked except paused`() {
        val aniListStatuses = listOf(
            Anilist.PLAN_TO_READ,
            Anilist.READING,
            Anilist.REREADING,
            Anilist.DROPPED,
            Anilist.COMPLETED,
        )
        val myAnimeListStatuses = listOf(
            MyAnimeList.PLAN_TO_READ,
            MyAnimeList.READING,
            MyAnimeList.REREADING,
            MyAnimeList.DROPPED,
            MyAnimeList.COMPLETED,
        )

        aniListStatuses.forEach { mark("Solo Leveling", aniListWork(1, "Solo Leveling", status = it)) shouldNotBe null }
        myAnimeListStatuses.forEach {
            mark("Solo Leveling", myAnimeListWork(1, "Solo Leveling", status = it)) shouldNotBe null
        }
        mark("Solo Leveling", aniListWork(1, "Solo Leveling", status = Anilist.ON_HOLD)).shouldBeNull()
        mark("Solo Leveling", myAnimeListWork(1, "Solo Leveling", status = MyAnimeList.ON_HOLD)).shouldBeNull()
    }

    @Test
    fun `the same work on both lists is followed on both, up to the furthest chapter`() {
        val listedWorks = arrayOf(
            aniListWork(1, "Na Honjaman Level Up", chapter = 57.0, myAnimeListId = 5),
            myAnimeListWork(5, "Solo Leveling", chapter = 55.0),
        )

        val both = listOf(Anilist.ID, MyAnimeList.ID) to 57.0
        mark("Solo Leveling", *listedWorks).firmTrackersAndChapter() shouldBe both
        mark("Na Honjaman Level Up", *listedWorks).firmTrackersAndChapter() shouldBe both
    }

    @Test
    fun `paused on one list, only the other counts`() {
        mark(
            "Solo Leveling",
            aniListWork(1, "Solo Leveling", chapter = 80.0, status = Anilist.ON_HOLD, myAnimeListId = 5),
            myAnimeListWork(5, "Solo Leveling", chapter = 55.0),
        ).firmTrackersAndChapter() shouldBe (listOf(MyAnimeList.ID) to 55.0)
    }

    @Test
    fun `a novel doesn't get in the way of the comic with its name`() {
        mark(
            "Solo Leveling",
            aniListWork(1, "Solo Leveling", chapter = 270.0, format = WorkFormat.Novel),
            aniListWork(2, "Solo Leveling", chapter = 57.0),
        ).firmTrackersAndChapter() shouldBe (listOf(Anilist.ID) to 57.0)
    }

    @Test
    fun `without an id, a shared title and author join two works under any of their names`() {
        val listedWorks = arrayOf(
            aniListWork(1, "Vagabond", "Wanderer of Edo", authors = listOf("Takehiko Inoue")),
            myAnimeListWork(5, "The Wanderer", "wanderer of edo", authors = listOf("Inoue Takehiko")),
        )

        val both = listOf(Anilist.ID, MyAnimeList.ID) to null
        mark("Vagabond", *listedWorks).firmTrackersAndChapter() shouldBe both
        mark("The Wanderer", *listedWorks).firmTrackersAndChapter() shouldBe both
    }

    @Test
    fun `without an id, the same original title and start year join two works`() {
        mark(
            "Vagabond",
            aniListWork(1, "Vagabond", "バガボンド", originalTitle = "バガボンド", startYear = 1998),
            myAnimeListWork(5, "Bagabondo", "バガボンド", originalTitle = "バガボンド", startYear = 1998),
        ).firmTrackersAndChapter() shouldBe (listOf(Anilist.ID, MyAnimeList.ID) to null)
    }

    @Test
    fun `without an id, the same title by another author in another year is another work`() {
        mark(
            "The Hero",
            aniListWork(1, "The Hero", authors = listOf("Ana Paz"), startYear = 2001),
            myAnimeListWork(5, "The Hero", authors = listOf("Kim Dan"), startYear = 2019),
        ).shouldBeDoubtful()
    }

    @Test
    fun `without an id, a one-shot isn't its series`() {
        mark(
            "The Hero",
            aniListWork(1, "The Hero", authors = listOf("Ana Paz"), format = WorkFormat.OneShot),
            myAnimeListWork(5, "The Hero", authors = listOf("Ana Paz")),
        ).shouldBeDoubtful()
    }

    @Test
    fun `without an id, several candidates join none`() {
        val works = joinLists(
            listOf(
                aniListWork(1, "The Hero", authors = listOf("Ana Paz")),
                myAnimeListWork(5, "The Hero", authors = listOf("Ana Paz")),
                myAnimeListWork(6, "The Hero", authors = listOf("Ana Paz")),
            ),
        )

        works.map { it.listedWorks.size } shouldBe listOf(1, 1, 1)
    }

    @Test
    fun `an id AniList reports isn't second-guessed by title`() {
        val works = joinLists(
            listOf(
                aniListWork(1, "The Hero", authors = listOf("Ana Paz"), myAnimeListId = 9),
                myAnimeListWork(5, "The Hero", authors = listOf("Ana Paz")),
            ),
        )

        works.size shouldBe 2
    }

    @Test
    fun `similar, short and shared titles are doubtful`() {
        val hero = aniListWork(1, "The Hero of the Tower", "HotT")

        mark("The Hero of the Tower Official", hero).shouldBeDoubtful()
        mark("hott", hero).shouldBeDoubtful()
        mark("The Hero of the Tower", hero, aniListWork(2, "The Hero of the Tower")).shouldBeDoubtful()
    }

    @Test
    fun `your library goes before your lists`() {
        mark("Solo Leveling", aniListWork(1, "Solo Leveling", chapter = 57.0), library = listOf(entry("Solo Leveling")))
            .shouldBe(TitleMatch.Exact(10, chapter = 30.0))
    }

    @Test
    fun `a doubtful match of your library goes before a doubtful one of your lists`() {
        mark(
            "The Hero of the Tower Official",
            aniListWork(1, "The Hero of the Tower"),
            library = listOf(entry("The Hero of the Tower")),
        ) shouldBe TitleMatch.Possible(10)
    }

    @Test
    fun `a firm match of your lists beats a doubtful one of your library and isn't asked about`() {
        val title = "Return of the Hero Side Story"
        val library = listOf(entry("Return of the Hero"))
        val listedWork = aniListWork(1, title, chapter = 5.0)

        mark(title, listedWork, library = library).firmTrackersAndChapter() shouldBe (listOf(Anilist.ID) to 5.0)
        pageLinkState(
            matcherOf(library, joinLists(listOf(listedWork))),
            WorkLinks.EMPTY,
            page,
            title,
            isFavorite = false,
        ) shouldBe PageLinkState.None
    }

    @Test
    fun `a page refused for your work can be one of your lists`() {
        val library = listOf(entry("Solo Leveling"))
        val links = WorkLinks.EMPTY.refuse(page, library.single().page)

        mark("Solo Leveling", aniListWork(1, "Solo Leveling", chapter = 57.0), library = library, links = links)
            .firmTrackersAndChapter() shouldBe (listOf(Anilist.ID) to 57.0)
    }

    @Test
    fun `a saved work is known by its titles on the list it isn't tracked on`() {
        val library = listOf(entry("Solo Leveling", remoteIds = mapOf(MyAnimeList.ID to 5L)))

        mark("Na Honjaman Level Up", aniListWork(1, "Na Honjaman Level Up", myAnimeListId = 5), library = library)
            .shouldBe(TitleMatch.Exact(10, chapter = 30.0))
    }

    private fun pageOf(
        aniListId: String? = null,
        author: String? = null,
        artist: String? = null,
        altTitles: List<String> = emptyList(),
    ) = Manga.create().copy(
        title = "The Hero",
        author = author,
        artist = artist,
        altTitles = altTitles,
        trackers = aniListId?.let { mapOf(MangaTracker.AniList to it) }.orEmpty(),
    )

    private val hero = FollowedWork(
        listOf(aniListWork(1, "The Hero", "Yeongung", authors = listOf("Kim Dan", "김단"), myAnimeListId = 5)),
    )

    private fun isAnother(page: Manga) = isAnotherWork(page, "The Hero", hero)

    @Test
    fun `a page with your list's id, an author or another title in common is your work`() {
        isAnother(pageOf(aniListId = "1", author = "Someone Else")) shouldBe false
        isAnother(pageOf(author = "Park Bo, Dan Kim", altTitles = listOf("Another"))) shouldBe false
        isAnother(pageOf(author = "Someone Else", artist = "Kim Dan (김단)")) shouldBe false
        isAnother(pageOf(author = "Someone Else", altTitles = listOf("yeongung"))) shouldBe false
    }

    @Test
    fun `a page with another id is another work even with the same author`() {
        isAnother(pageOf(aniListId = "2", author = "Kim Dan")) shouldBe true
    }

    @Test
    fun `a page with other authors or titles and none in common is another work`() {
        isAnother(pageOf(author = "Someone Else")) shouldBe true
        isAnother(pageOf(altTitles = listOf("The Hero", "Der Held"))) shouldBe true
        isAnother(pageOf(author = "Someone Else", altTitles = listOf("The Hero"))) shouldBe true
    }

    @Test
    fun `a page that reports nothing to compare isn't questioned`() {
        isAnother(pageOf()) shouldBe false
        isAnother(pageOf(author = "", altTitles = listOf("the hero"))) shouldBe false
    }
}
