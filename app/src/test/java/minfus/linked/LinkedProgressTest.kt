package minfus.linked

import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.chapter.model.Chapter

class LinkedProgressTest {

    private fun chapter(number: String, read: Boolean = false) =
        Chapter.create().copy(id = number.hashCode().toLong(), number = number, name = "Chapter $number", read = read)

    private fun chapters(upTo: Int, readUpTo: Int = 0) = (1..upTo).map { chapter("$it", read = it <= readUpTo) }

    private fun List<Chapter>.numbers() = map { it.chapterNumber }

    @Test
    fun `uneven trackers make your progress the furthest of them`() {
        val progress = yourProgress(listOf(57.0, 55.0), chapters(upTo = 60, readUpTo = 30))

        progress shouldBe 57.0
        val outcome = openingOutcome(progress, chapters(upTo = 60)) as OpeningOutcome.Mark
        outcome.chapters.numbers() shouldBe (1..57).map { it.toDouble() }
    }

    @Test
    fun `without trackers your progress is your entry's`() {
        val progress = yourProgress(emptyList(), chapters(upTo = 60, readUpTo = 30))

        progress shouldBe 30.0
        val outcome = openingOutcome(progress, chapters(upTo = 60)) as OpeningOutcome.Mark
        outcome.chapters.numbers() shouldBe (1..30).map { it.toDouble() }
    }

    @Test
    fun `an entry ahead of its trackers sets your progress`() {
        yourProgress(listOf(57.0, 57.0), chapters(upTo = 70, readUpTo = 60)) shouldBe 60.0
    }

    @Test
    fun `a tracker's saved progress counts like a refreshed one`() {
        // A tracker that didn't answer is passed in with its last saved chapter
        yourProgress(listOf(57.0, 55.0), emptyList()) shouldBe 57.0
    }

    @Test
    fun `no trackers and nothing read means no progress and nothing marked`() {
        val progress = yourProgress(listOf(0.0), chapters(upTo = 10))

        progress.shouldBeNull()
        openingOutcome(progress, chapters(upTo = 10)) shouldBe OpeningOutcome.Nothing
    }

    @Test
    fun `finishing a chapter on the page marks your entry up to it`() {
        val entryChapters = chapters(upTo = 60, readUpTo = 57)

        chaptersReadUpTo(entryChapters, 58.0).numbers() shouldBe listOf(58.0)
    }

    @Test
    fun `rereading an earlier chapter marks nothing`() {
        chaptersReadUpTo(chapters(upTo = 60, readUpTo = 58), 40.0).shouldBeEmpty()
    }

    @Test
    fun `chapters already read are left as they are`() {
        val pageChapters = chapters(upTo = 60, readUpTo = 20)

        val outcome = openingOutcome(57.0, pageChapters) as OpeningOutcome.Mark
        outcome.chapters.numbers() shouldBe (21..57).map { it.toDouble() }
    }

    @Test
    fun `a page whose last chapter is below your progress marks nothing and says how far it goes`() {
        openingOutcome(57.0, chapters(upTo = 50)) shouldBe OpeningOutcome.PageBehind(pageMax = 50.0, progress = 57.0)
    }

    @Test
    fun `a page already read up to your progress marks nothing`() {
        openingOutcome(57.0, chapters(upTo = 60, readUpTo = 57)) shouldBe OpeningOutcome.Nothing
    }

    @Test
    fun `unnumbered chapters are neither marked nor counted for the page's last chapter`() {
        val extra = chapter("Extra")
        val pageChapters = chapters(upTo = 50) + extra

        extra.isRecognizedNumber shouldBe false
        openingOutcome(57.0, pageChapters) shouldBe OpeningOutcome.PageBehind(pageMax = 50.0, progress = 57.0)
        val outcome = openingOutcome(30.0, pageChapters) as OpeningOutcome.Mark
        outcome.chapters.numbers() shouldBe (1..30).map { it.toDouble() }
    }

    @Test
    fun `unnumbered chapters read in your entry don't count for your progress`() {
        val entryChapters = chapters(upTo = 30, readUpTo = 30) + chapter("Extra", read = true)

        yourProgress(emptyList(), entryChapters) shouldBe 30.0
    }

    @Test
    fun `a page with no numbered chapters marks nothing`() {
        openingOutcome(57.0, listOf(chapter("Extra"))) shouldBe OpeningOutcome.Nothing
    }
}
