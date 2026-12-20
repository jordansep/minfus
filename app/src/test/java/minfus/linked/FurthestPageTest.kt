package minfus.linked

import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.chapter.model.Chapter

class FurthestPageTest {

    private var nextChapterId = 0L

    private fun chapter(number: String, read: Boolean = false, scanlators: List<String> = emptyList()) =
        Chapter.create().copy(
            id = nextChapterId++,
            number = number,
            name = "Chapter $number",
            read = read,
            scanlators = scanlators,
        )

    private fun chapters(upTo: Int, readUpTo: Int = 0) =
        (1..upTo).map { chapter("$it", read = it <= readUpTo) }

    @Test
    fun `a page ahead counts the chapters above your page's highest`() {
        extraChapters(yourChapters = chapters(upTo = 60), pageChapters = chapters(upTo = 63)) shouldBe 3
    }

    @Test
    fun `a page level with yours or behind has no extra chapters`() {
        extraChapters(yourChapters = chapters(upTo = 60), pageChapters = chapters(upTo = 60)) shouldBe 0
        extraChapters(yourChapters = chapters(upTo = 60), pageChapters = chapters(upTo = 50)) shouldBe 0
    }

    @Test
    fun `two scanlations of a chapter count once`() {
        val scanlationsOf61 = listOf(chapter("61", scanlators = listOf("A")), chapter("61", scanlators = listOf("B")))
        val pageChapters = chapters(upTo = 60) + scanlationsOf61

        extraChapters(yourChapters = chapters(upTo = 60), pageChapters = pageChapters) shouldBe 1
    }

    @Test
    fun `every numbered chapter of a page counts when your page has none`() {
        extraChapters(yourChapters = emptyList(), pageChapters = chapters(upTo = 5) + chapter("Extra")) shouldBe 5
    }

    @Test
    fun `read to 60 with a page to 63 opens the page's 61`() {
        val yourChapters = chapters(upTo = 60, readUpTo = 60)
        val pageChapters = chapters(upTo = 63, readUpTo = 60)

        val page = furthestLinkedPage(60.0, yourChapters, listOf("MangaKakalot" to pageChapters))

        page shouldBe "MangaKakalot"
        nextChapterAfter(60.0, pageChapters)?.chapterNumber shouldBe 61.0
    }

    @Test
    fun `the page with the highest chapter is chosen among several`() {
        val linkedPages = listOf("A" to chapters(upTo = 62), "B" to chapters(upTo = 65), "C" to chapters(upTo = 63))

        furthestLinkedPage(60.0, chapters(upTo = 60), linkedPages) shouldBe "B"
    }

    @Test
    fun `a page below your progress is never chosen`() {
        val linkedPages = listOf("Seasonal" to chapters(upTo = 12))

        furthestLinkedPage(60.0, chapters(upTo = 50, readUpTo = 50), linkedPages).shouldBeNull()
    }

    @Test
    fun `a page below your progress gives way to one that reaches it`() {
        val linkedPages = listOf("Ahead" to chapters(upTo = 63), "Seasonal" to chapters(upTo = 12))

        furthestLinkedPage(60.0, chapters(upTo = 60), linkedPages) shouldBe "Ahead"
    }

    @Test
    fun `your page wins a tie`() {
        val linkedPages = listOf("MangaKakalot" to chapters(upTo = 63))

        furthestLinkedPage(60.0, chapters(upTo = 63, readUpTo = 60), linkedPages).shouldBeNull()
    }

    @Test
    fun `your page ahead wins`() {
        furthestLinkedPage(60.0, chapters(upTo = 70), listOf("MangaKakalot" to chapters(upTo = 63))).shouldBeNull()
    }

    @Test
    fun `without progress the highest page opens from its first unread numbered chapter`() {
        val pageChapters = listOf(chapter("Extra")) + chapters(upTo = 20)

        furthestLinkedPage(null, chapters(upTo = 10), listOf("MangaKakalot" to pageChapters)) shouldBe "MangaKakalot"
        nextChapterAfter(null, pageChapters)?.chapterNumber shouldBe 1.0
    }

    @Test
    fun `no linked pages chooses nothing`() {
        furthestLinkedPage<String>(60.0, chapters(upTo = 60), emptyList()).shouldBeNull()
    }

    @Test
    fun `unnumbered chapters don't make a page go further`() {
        val pageChapters = chapters(upTo = 60) + chapter("Extra")

        furthestLinkedPage(60.0, chapters(upTo = 60), listOf("MangaKakalot" to pageChapters)).shouldBeNull()
    }

    @Test
    fun `the next chapter skips read ones and goes by number`() {
        val pageChapters = listOf(chapter("63"), chapter("61", read = true), chapter("62"), chapter("60"))

        nextChapterAfter(60.0, pageChapters)?.chapterNumber shouldBe 62.0
    }

    @Test
    fun `nothing unread after your progress gives no chapter`() {
        nextChapterAfter(63.0, chapters(upTo = 63)).shouldBeNull()
    }
}
