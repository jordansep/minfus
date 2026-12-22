package minfus.linked

import eu.kanade.presentation.util.formatChapterNumber
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.manga.model.Manga

class TitleMatcherTest {

    private fun matcherOf(vararg entries: TitleEntry) = TitleMatcher(entries.toList())

    private fun workEntry(mangaId: Long, titles: List<String>, chapter: Double?) = TitleEntry(
        mangaId = mangaId,
        page = PageRef(sourceId = 1, url = "/manga/$mangaId"),
        title = titles.first(),
        titles = titles,
        chapter = chapter,
        remoteIds = emptyMap(),
        savedAt = Manga.UNKNOWN_FAVORITE_AT,
    )

    @Test
    fun `matches a title exactly despite case and punctuation`() {
        val matcher = matcherOf(workEntry(1, listOf("Ore dake Level Up na Ken", "solo leveling"), chapter = null))

        matcher.match("Solo Leveling!") shouldBe TitleMatch.Exact(1, chapter = null)
    }

    @Test
    fun `matches a title exactly despite accents`() {
        val matcher = matcherOf(workEntry(1, listOf("lucifer el regreso"), chapter = null))

        matcher.match("Lúcifer: El Regreso") shouldBe TitleMatch.Exact(1, chapter = null)
    }

    @Test
    fun `normalizes accents, case, punctuation and spaces`() {
        normalizeTitle("  Lúcifer:   El  Regreso!! ") shouldBe "lucifer el regreso"
    }

    @Test
    fun `only offers a possible match for a title two works share`() {
        val matcher = matcherOf(
            workEntry(1, listOf("The Hero"), chapter = 10.0),
            workEntry(2, listOf("the hero!"), chapter = null),
        )

        val match = matcher.match("The Hero")

        (match is TitleMatch.Possible && match.mangaId in setOf(1L, 2L)) shouldBe true
    }

    @Test
    fun `never matches a short title exactly`() {
        val matcher = matcherOf(workEntry(1, listOf("ORV", "Omniscient Reader"), chapter = 57.0))

        matcher.match("orv") shouldBe TitleMatch.Possible(1)
    }

    @Test
    fun `needs five characters besides spaces for an exact match`() {
        val matcher = matcherOf(
            workEntry(1, listOf("Nana"), chapter = null),
            workEntry(2, listOf("Ao Ha"), chapter = null),
            workEntry(3, listOf("Gantz"), chapter = null),
        )

        matcher.match("Nana") shouldBe TitleMatch.Possible(1)
        matcher.match("Ao Ha") shouldBe TitleMatch.Possible(2)
        matcher.match("Gantz") shouldBe TitleMatch.Exact(3, chapter = null)
    }

    @Test
    fun `keeps the kana voicing marks`() {
        val matcher = matcherOf(workEntry(1, listOf("が"), chapter = null))

        normalizeTitle("が") shouldBe "が"
        normalizeTitle("ｶﾞ") shouldBe "ガ"
        matcher.match("か").shouldBeNull()
    }

    @Test
    fun `counts each hangul syllable as one character`() {
        val matcher = matcherOf(workEntry(1, listOf("괴물"), chapter = null))

        normalizeTitle("괴물").length shouldBe 2
        matcher.match("괴물") shouldBe TitleMatch.Possible(1)
    }

    @Test
    fun `offers a possible match for reordered words`() {
        val matcher = matcherOf(workEntry(1, listOf("The Max Level Hero Has Returned"), chapter = null))

        matcher.match("Hero Has Returned: The Max Level") shouldBe TitleMatch.Possible(1)
    }

    @Test
    fun `offers a possible match when nearly every word is shared`() {
        val matcher = matcherOf(
            workEntry(1, listOf("The Greatest Estate Developer of the Kingdom in Another World"), chapter = null),
        )

        matcher.match("The Greatest Estate Developer of the New Kingdom in Another World") shouldBe
            TitleMatch.Possible(1)
        matcher.match("The Greatest Developer of Another Kingdom").shouldBeNull()
    }

    @Test
    fun `offers a possible match when a title of three words or more contains the other`() {
        val matcher = matcherOf(workEntry(1, listOf("The Beginning After the End"), chapter = null))

        matcher.match("The Beginning After the End Official") shouldBe TitleMatch.Possible(1)
        matcher.match("Beginning After") shouldBe null
    }

    @Test
    fun `ignores a containing title when the contained one has fewer than three words`() {
        val matcher = matcherOf(workEntry(1, listOf("Solo Leveling"), chapter = null))

        matcher.match("Solo Leveling Ragnarok").shouldBeNull()
    }

    @Test
    fun `offers a possible match from exactly three contained words`() {
        val matcher = matcherOf(
            workEntry(1, listOf("Tower of God"), chapter = null),
            workEntry(2, listOf("Blue Lock"), chapter = null),
        )

        matcher.match("Tower of God Official") shouldBe TitleMatch.Possible(1)
        matcher.match("Blue Lock Episode Nagi").shouldBeNull()
    }

    @Test
    fun `ignores unrelated and blank titles`() {
        val matcher = matcherOf(workEntry(1, listOf("Solo Leveling"), chapter = null))

        matcher.match("Unrelated Title").shouldBeNull()
        matcher.match("").shouldBeNull()
        matcher.match("!!!").shouldBeNull()
    }

    @Test
    fun `matches nothing before the index is built`() {
        TitleMatcher.EMPTY.match("Solo Leveling").shouldBeNull()
    }

    @Test
    fun `keeps the furthest chapter read on the trackers`() {
        val matcher = matcherOf(workEntry(1, listOf("Solo Leveling"), furthestChapter(listOf(57.0, 55.5))))

        val match = matcher.match("Solo Leveling")

        match shouldBe TitleMatch.Exact(1, chapter = 57.0)
    }

    @Test
    fun `badges show whole chapters without decimals`() {
        formatChapterNumber(57.0) shouldBe "57"
        formatChapterNumber(55.5) shouldBe "55.5"
    }

    @Test
    fun `keeps no chapter when the trackers have no progress`() {
        furthestChapter(listOf(0.0)).shouldBeNull()
        furthestChapter(emptyList()).shouldBeNull()
    }
}
