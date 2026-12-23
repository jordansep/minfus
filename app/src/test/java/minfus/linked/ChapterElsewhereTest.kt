package minfus.linked

import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.chapter.model.Chapter

class ChapterElsewhereTest {

    private val yourPage = PageRef(sourceId = 1, url = "/yours")
    private val linkedPage = PageRef(sourceId = 2, url = "/linked")
    private val otherLinkedPage = PageRef(sourceId = 3, url = "/other")
    private val links = WorkLinks.EMPTY
        .link(linkedPage, "Work", yourPage)
        .link(otherLinkedPage, "Work", yourPage)

    private fun chapter(id: Long, number: String) = Chapter.create().copy(id = id, number = number)

    @Test
    fun `your page has its linked pages to go on with`() {
        otherPagesOf(links, yourPage, isYourPage = true) shouldBe listOf(linkedPage, otherLinkedPage)
    }

    @Test
    fun `a linked page has your page first and then the others`() {
        otherPagesOf(links, linkedPage, isYourPage = false) shouldBe listOf(yourPage, otherLinkedPage)
    }

    @Test
    fun `a page that isn't linked has no others`() {
        otherPagesOf(links, PageRef(sourceId = 9, url = "/alone"), isYourPage = false).shouldBeEmpty()
    }

    @Test
    fun `a page whose last update failed is left out`() {
        val failingLinks = links.recordUpdate(linkedPage, succeeded = false)

        otherPagesOf(failingLinks, yourPage, isYourPage = true) shouldBe listOf(otherLinkedPage)
    }

    @Test
    fun `another page on the same source is left out`() {
        val sameSourceLinks = links.link(PageRef(sourceId = 1, url = "/again"), "Work", yourPage)

        otherPagesOf(sameSourceLinks, yourPage, isYourPage = true) shouldBe listOf(linkedPage, otherLinkedPage)
    }

    @Test
    fun `the same chapter is the one with its number`() {
        val pageChapters = listOf(chapter(1, "4"), chapter(2, "5"), chapter(3, "5.5"))

        sameChapter(chapter(9, "5"), pageChapters)?.id shouldBe 2
        sameChapter(chapter(9, "6"), pageChapters).shouldBeNull()
    }

    @Test
    fun `a chapter without a number has no equal`() {
        val unnumbered = Chapter.create()

        sameChapter(unnumbered, listOf(unnumbered)).shouldBeNull()
    }
}
