package minfus.linked

import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Test

class WorkLinksTest {

    private val workPage = PageRef(sourceId = 1, url = "/asura/solo-leveling")
    private val work = TitleEntry(
        mangaId = 10,
        page = workPage,
        title = "Solo Leveling",
        titles = listOf("Solo Leveling", "Na Honjaman Level Up"),
        chapter = 57.0,
    )
    private val matcher = TitleMatcher(listOf(work))

    private val otherPage = PageRef(sourceId = 2, url = "/kakalot/solo-leveling")

    private fun stateOf(links: WorkLinks, title: String, page: PageRef = otherPage, isFavorite: Boolean = false) =
        pageLinkState(matcher, links, page, title, isFavorite)

    @Test
    fun `a firm match that isn't linked yet links itself when opened`() {
        stateOf(WorkLinks.EMPTY, "Solo Leveling!") shouldBe PageLinkState.Firm(work)
    }

    @Test
    fun `a possible match that isn't linked yet asks when opened`() {
        stateOf(WorkLinks.EMPTY, "Na Honjaman Level Up Official") shouldBe PageLinkState.Possible(work)
    }

    @Test
    fun `answering yes links the page`() {
        val links = WorkLinks.EMPTY.link(otherPage, "Na Honjaman Level Up Official", workPage)

        stateOf(links, "Na Honjaman Level Up Official") shouldBe PageLinkState.Linked(work)
        links.workOf(otherPage) shouldBe workPage
    }

    @Test
    fun `answering no stops asking and marking the page`() {
        val links = WorkLinks.EMPTY.refuse(otherPage, workPage)

        stateOf(links, "Na Honjaman Level Up Official") shouldBe PageLinkState.None
        recognize(matcher, links, otherPage, "Na Honjaman Level Up Official").shouldBeNull()
    }

    @Test
    fun `undoing or unlinking counts as no`() {
        val links = WorkLinks.EMPTY
            .link(otherPage, "Solo Leveling", workPage)
            .unlink(otherPage, workPage)

        links.workOf(otherPage).shouldBeNull()
        stateOf(links, "Solo Leveling") shouldBe PageLinkState.None
        recognize(matcher, links, otherPage, "Solo Leveling").shouldBeNull()
    }

    @Test
    fun `a refusal only covers its own page`() {
        val links = WorkLinks.EMPTY.refuse(otherPage, workPage)
        val thirdPage = PageRef(sourceId = 3, url = "/third/solo-leveling")

        stateOf(links, "Solo Leveling", page = thirdPage) shouldBe PageLinkState.Firm(work)
    }

    @Test
    fun `your work lists the pages linked to it`() {
        val links = WorkLinks.EMPTY.link(otherPage, "Solo Leveling", workPage)

        stateOf(links, "Solo Leveling", page = workPage, isFavorite = true) shouldBe
            PageLinkState.Work(listOf(LinkedPage(otherPage, "Solo Leveling", workPage)))
    }

    @Test
    fun `unlinking from your work removes the page from its list`() {
        val links = WorkLinks.EMPTY
            .link(otherPage, "Solo Leveling", workPage)
            .unlink(otherPage, workPage)

        links.pagesOf(workPage) shouldBe emptyList()
    }

    @Test
    fun `your own saved page never links or asks`() {
        stateOf(WorkLinks.EMPTY, "Solo Leveling", page = workPage, isFavorite = true) shouldBe
            PageLinkState.Work(emptyList())
    }

    @Test
    fun `a page that just left the library doesn't link to itself`() {
        stateOf(WorkLinks.EMPTY, "Solo Leveling", page = workPage) shouldBe PageLinkState.None
        recognize(matcher, WorkLinks.EMPTY, workPage, "Solo Leveling").shouldBeNull()
    }

    @Test
    fun `a linked page saved in the library counts as a work of its own`() {
        val savedPage = PageRef(sourceId = 2, url = "/kakalot/saved")
        val savedWork = TitleEntry(11, savedPage, "Solo Leveling", listOf("Solo Leveling"), chapter = null)
        val matcherWithSavedPage = TitleMatcher(listOf(work, savedWork))
        val links = WorkLinks.EMPTY
            .link(otherPage, "Solo Leveling", workPage)
            .link(savedPage, "Solo Leveling", workPage)

        pageLinkState(matcherWithSavedPage, links, workPage, "Solo Leveling", isFavorite = true) shouldBe
            PageLinkState.Work(listOf(LinkedPage(otherPage, "Solo Leveling", workPage)))
        linkedPagesInLibrary(links, matcherWithSavedPage) shouldBe
            listOf(LinkedPage(otherPage, "Solo Leveling", workPage))
    }

    @Test
    fun `a linked page leads to your work`() {
        val links = WorkLinks.EMPTY.link(otherPage, "Solo Leveling", workPage)

        linkedWorkOf(matcher, links, otherPage) shouldBe work
    }

    @Test
    fun `a linked page is marked firm with your chapter even when its title only matches as possible`() {
        val title = "Na Honjaman Level Up Official"
        val links = WorkLinks.EMPTY.link(otherPage, title, workPage)

        recognize(matcher, links, otherPage, title) shouldBe TitleMatch.Exact(10, chapter = 57.0)
    }

    @Test
    fun `links of a work that left the library are ignored until it returns`() {
        val links = WorkLinks.EMPTY.link(otherPage, "Some Other Title", workPage)
        val matcherWithoutWork = TitleMatcher(emptyList())

        pageLinkState(matcherWithoutWork, links, otherPage, "Some Other Title", isFavorite = false) shouldBe
            PageLinkState.None
        linkedWorkOf(matcherWithoutWork, links, otherPage).shouldBeNull()
        stateOf(links, "Some Other Title") shouldBe PageLinkState.Linked(work)
    }

    @Test
    fun `only pages linked to a work in the library count as linked`() {
        val thirdPage = PageRef(sourceId = 3, url = "/third/gone")
        val goneWorkPage = PageRef(sourceId = 5, url = "/gone/work")
        val links = WorkLinks.EMPTY
            .link(otherPage, "Solo Leveling", workPage)
            .link(thirdPage, "Gone", goneWorkPage)

        linkedPagesInLibrary(links, matcher) shouldBe listOf(LinkedPage(otherPage, "Solo Leveling", workPage))
    }

    @Test
    fun `linking a page again replaces its old link`() {
        val newWorkPage = PageRef(sourceId = 4, url = "/new/work")
        val links = WorkLinks.EMPTY
            .link(otherPage, "Solo Leveling", workPage)
            .link(otherPage, "Solo Leveling", newWorkPage)

        links.workOf(otherPage) shouldBe newWorkPage
        links.pagesOf(workPage) shouldBe emptyList()
    }

    @Test
    fun `links and refusals survive being saved and read back`() {
        val links = WorkLinks.EMPTY
            .link(otherPage, "Solo Leveling", workPage)
            .refuse(PageRef(sourceId = 3, url = "/third/solo-leveling"), workPage)

        Json.decodeFromString<WorkLinks>(Json.encodeToString(links)) shouldBe links
    }

    @Test
    fun `a failed update marks the linked page failing until one works`() {
        val failing = WorkLinks.EMPTY.link(
            otherPage,
            "Solo Leveling",
            workPage,
        ).recordUpdate(otherPage, succeeded = false)

        failing.failing shouldBe setOf(otherPage)
        failing.recordUpdate(otherPage, succeeded = true).failing shouldBe emptySet()
    }

    @Test
    fun `unlinking forgets that the page was failing`() {
        val failing = WorkLinks.EMPTY.link(
            otherPage,
            "Solo Leveling",
            workPage,
        ).recordUpdate(otherPage, succeeded = false)

        failing.unlink(otherPage, workPage).failing shouldBe emptySet()
    }

    @Test
    fun `a links file written before failing pages were kept still reads`() {
        val oldFile = """{"linked":[],"refused":[]}"""

        Json.decodeFromString<WorkLinks>(oldFile) shouldBe WorkLinks.EMPTY
    }
}
