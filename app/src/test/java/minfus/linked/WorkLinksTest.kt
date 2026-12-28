package minfus.linked

import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Test
import tachiyomi.domain.manga.model.Manga

class WorkLinksTest {

    private val workPage = PageRef(sourceId = 1, url = "/asura/solo-leveling")
    private val work = TitleEntry(
        mangaId = 10,
        page = workPage,
        title = "Solo Leveling",
        titles = listOf("Solo Leveling", "Na Honjaman Level Up"),
        chapter = 57.0,
        remoteIds = emptyMap(),
        savedAt = Manga.UNKNOWN_FAVORITE_AT,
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
    fun `a refusal holds when the two pages swap places`() {
        val links = WorkLinks.EMPTY.refuse(workPage, otherPage)

        recognize(matcher, links, otherPage, "Solo Leveling").shouldBeNull()
    }

    @Test
    fun `works refused for each other stay apart whichever one is in the library`() {
        val links = WorkLinks.EMPTY.refuseEachOther(listOf(otherPage, workPage))

        recognize(matcher, links, otherPage, "Solo Leveling").shouldBeNull()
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
        val savedWork = work.copy(mangaId = 11, page = savedPage)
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

    private val extraPage = PageRef(sourceId = 3, url = "/extra")

    private fun merge(links: WorkLinks) = links.merge(workPage, listOf(LinkedPage(otherPage, "Other", workPage)))

    @Test
    fun `merging links the other entry and the pages linked to it`() {
        val links = merge(WorkLinks.EMPTY.link(extraPage, "Extra", otherPage))

        links.linked shouldBe
            listOf(LinkedPage(otherPage, "Other", workPage), LinkedPage(extraPage, "Extra", workPage))
    }

    @Test
    fun `merging never links the kept entry to itself`() {
        merge(WorkLinks.EMPTY.link(workPage, "Solo Leveling", otherPage)).linked shouldBe
            listOf(LinkedPage(otherPage, "Other", workPage))
    }

    @Test
    fun `a page refused for the entry that leaves isn't marked or linked to the kept one`() {
        val links = merge(WorkLinks.EMPTY.refuse(extraPage, otherPage))

        stateOf(links, "Solo Leveling", page = extraPage) shouldBe PageLinkState.None
        recognize(matcher, links, extraPage, "Solo Leveling").shouldBeNull()
    }

    @Test
    fun `an entry that wasn't the same as the one that leaves isn't the same as the kept one`() {
        merge(WorkLinks.EMPTY.refuse(otherPage, extraPage)).isRefused(workPage, extraPage) shouldBe true
    }

    @Test
    fun `a page linked to the kept entry isn't refused for it after merging`() {
        val linkedToOther = WorkLinks.EMPTY.link(extraPage, "Extra", otherPage).refuse(extraPage, workPage)
        val linkedToKept = WorkLinks.EMPTY.link(extraPage, "Extra", workPage).refuse(extraPage, otherPage)

        for (links in listOf(linkedToOther, linkedToKept)) {
            val mergedLinks = merge(links)
            mergedLinks.workOf(extraPage) shouldBe workPage
            mergedLinks.isRefused(extraPage, workPage) shouldBe false
        }
    }

    @Test
    fun `works that aren't the same don't stay linked to each other`() {
        val links = WorkLinks.EMPTY
            .link(otherPage, "Other", workPage)
            .link(extraPage, "Extra", workPage)
            .refuseEachOther(listOf(workPage, otherPage))

        links.linked shouldBe listOf(LinkedPage(extraPage, "Extra", workPage))
        links.isRefused(otherPage, workPage) shouldBe true
    }

    @Test
    fun `restoring undoes the merge and leaves later changes to other works`() {
        val unrelatedPage = PageRef(sourceId = 4, url = "/unrelated")
        val unrelatedWork = PageRef(sourceId = 5, url = "/work")
        val before = WorkLinks.EMPTY.link(extraPage, "Extra", otherPage).refuse(unrelatedPage, otherPage)
        val changedLater = merge(before).link(unrelatedPage, "Unrelated", unrelatedWork)

        changedLater.restore(before, works = setOf(workPage, otherPage)) shouldBe WorkLinks(
            linked = listOf(
                LinkedPage(unrelatedPage, "Unrelated", unrelatedWork),
                LinkedPage(extraPage, "Extra", otherPage),
            ),
            refused = setOf(RefusedPage(unrelatedPage, otherPage)),
        )
    }

    private val library = setOf(workPage)
    private val secondWork = PageRef(sourceId = 5, url = "/second/work")

    @Test
    fun `a phone without links takes all of a backup's, even of works outside the library`() {
        val backup = WorkLinks.EMPTY
            .link(otherPage, "Other", workPage)
            .link(extraPage, "Extra", secondWork)
            .refuse(extraPage, workPage)

        WorkLinks.EMPTY.addBackup(backup, library) shouldBe backup
    }

    @Test
    fun `a restored link whose work isn't in the library works once the work is saved`() {
        val backup = WorkLinks.EMPTY.link(otherPage, "Some Other Title", workPage)
        val links = WorkLinks.EMPTY.addBackup(backup, libraryWorks = emptySet())

        linkedWorkOf(TitleMatcher(emptyList()), links, otherPage).shouldBeNull()
        linkedWorkOf(matcher, links, otherPage) shouldBe work
    }

    @Test
    fun `a backup's links join the phone's, once however often it's restored`() {
        val phone = WorkLinks.EMPTY.link(otherPage, "Other", workPage).recordUpdate(otherPage, succeeded = false)
        val backup = WorkLinks.EMPTY.link(extraPage, "Extra", workPage).refuse(secondWork, workPage)

        val links = phone.addBackup(backup, library)

        links shouldBe WorkLinks(
            linked = listOf(LinkedPage(otherPage, "Other", workPage), LinkedPage(extraPage, "Extra", workPage)),
            refused = setOf(RefusedPage(secondWork, workPage)),
            failing = setOf(otherPage),
        )
        links.addBackup(backup, library) shouldBe links
    }

    @Test
    fun `a page linked to two works stays with the phone's unless only the backup's is in the library`() {
        val phone = WorkLinks.EMPTY.link(otherPage, "Other", workPage)
        val backup = WorkLinks.EMPTY.link(otherPage, "Other", secondWork)

        phone.addBackup(backup, setOf(workPage, secondWork)).workOf(otherPage) shouldBe workPage
        phone.addBackup(backup, setOf(workPage)).workOf(otherPage) shouldBe workPage
        phone.addBackup(backup, emptySet()).workOf(otherPage) shouldBe workPage
        phone.addBackup(backup, setOf(secondWork)) shouldBe backup
    }

    @Test
    fun `a page refused on the phone isn't linked by a backup, whichever of the two was refused`() {
        val backups = listOf(
            WorkLinks.EMPTY.link(otherPage, "Other", workPage),
            WorkLinks.EMPTY.link(workPage, "Solo Leveling", otherPage),
        )
        val phone = WorkLinks.EMPTY.refuse(otherPage, workPage)

        for (backup in backups) {
            phone.addBackup(backup, setOf(workPage, otherPage)) shouldBe phone
        }
    }

    @Test
    fun `a page refused on the phone keeps its link to a work outside the library`() {
        val phone = WorkLinks.EMPTY.link(otherPage, "Other", secondWork).refuse(otherPage, workPage)
        val backup = WorkLinks.EMPTY.link(otherPage, "Other", workPage)

        phone.addBackup(backup, library) shouldBe phone
    }

    @Test
    fun `a page linked on the phone isn't refused by a backup, whichever of the two was refused`() {
        val phone = WorkLinks.EMPTY.link(otherPage, "Other", workPage)

        phone.addBackup(WorkLinks.EMPTY.refuse(otherPage, workPage), library) shouldBe phone
        phone.addBackup(WorkLinks.EMPTY.refuse(workPage, otherPage), library) shouldBe phone
    }

    @Test
    fun `a page refused for one work is still linked to another by a backup`() {
        val phone = WorkLinks.EMPTY.refuse(otherPage, workPage)
        val backup = WorkLinks.EMPTY.link(otherPage, "Other", secondWork)

        val links = phone.addBackup(backup, library)

        links.workOf(otherPage) shouldBe secondWork
        links.isRefused(otherPage, workPage) shouldBe true
    }

    @Test
    fun `chained and crossed links show every library work and lead only to works in the library`() {
        val phone = WorkLinks.EMPTY.link(otherPage, "Other", workPage)
        val chain = phone.addBackup(WorkLinks.EMPTY.link(workPage, "Solo Leveling", secondWork), library)
        val cross = phone.addBackup(WorkLinks.EMPTY.link(workPage, "Solo Leveling", otherPage), library)

        for (links in listOf(chain, cross)) {
            stateOf(links, "Solo Leveling", page = workPage, isFavorite = true) shouldBe
                PageLinkState.Work(listOf(LinkedPage(otherPage, "Other", workPage)))
            linkedWorkOf(matcher, links, otherPage) shouldBe work
            linkedWorkOf(matcher, links, workPage).shouldBeNull()
        }
    }
}
