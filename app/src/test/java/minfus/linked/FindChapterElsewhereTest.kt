package minfus.linked

import eu.kanade.tachiyomi.source.Source
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.domain.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.source.service.SourceManager
import java.io.IOException
import kotlin.time.Instant

class FindChapterElsewhereTest {

    private val yours = Manga.create().copy(id = 1, source = 1, url = "/yours", favoriteAt = SAVED_AT)
    private val first = Manga.create().copy(id = 2, source = 2, url = "/first")
    private val second = Manga.create().copy(id = 3, source = 3, url = "/second")
    private val workLinks = WorkLinks.EMPTY
        .link(first.toPageRef(), "Work", yours.toPageRef())
        .link(second.toPageRef(), "Work", yours.toPageRef())

    private val linkStore = mockk<LinkStore> { coEvery { awaitLinks() } returns workLinks }
    private val getManga = mockk<GetManga> {
        listOf(yours, first, second).forEach { every { subscribe(it.url, it.source) } returns flowOf(it) }
    }
    private val getChaptersByMangaId = mockk<GetChaptersByMangaId> {
        listOf(yours, first, second).forEach { manga ->
            coEvery { await(manga.id, any()) } returns chaptersOf(manga, 1..5)
        }
    }
    private val sourceManager = mockk<SourceManager> {
        coEvery { this@mockk.get(any()) } answers { source(firstArg()) }
    }
    private val findChapterElsewhere =
        FindChapterElsewhere(linkStore, getManga, getChaptersByMangaId, sourceManager)

    private fun source(sourceId: Long) = mockk<Source> { every { name } returns "Source $sourceId" }

    private fun chaptersOf(manga: Manga, numbers: IntRange) = numbers.map {
        Chapter.create().copy(id = manga.id * 100 + it, mangaId = manga.id, number = "$it")
    }

    @Test
    fun `the first linked page with the chapter is offered with its source`() = runTest {
        val elsewhere = findChapterElsewhere.await(yours, chapterId = 103)

        elsewhere?.chapter?.id shouldBe 203
        elsewhere?.sourceName shouldBe "Source 2"
    }

    @Test
    fun `a page without the chapter gives way to the next`() = runTest {
        coEvery { getChaptersByMangaId.await(first.id, any()) } returns chaptersOf(first, 1..2)

        findChapterElsewhere.await(yours, chapterId = 103)?.chapter?.id shouldBe 303
    }

    @Test
    fun `a page whose extension isn't installed gives way to the next`() = runTest {
        coEvery { sourceManager.get(first.source) } returns null

        findChapterElsewhere.await(yours, chapterId = 103)?.chapter?.id shouldBe 303
    }

    @Test
    fun `a page whose row was cleared gives way to the next`() = runTest {
        every { getManga.subscribe(first.url, first.source) } returns flowOf(null)

        findChapterElsewhere.await(yours, chapterId = 103)?.chapter?.id shouldBe 303
    }

    @Test
    fun `from a linked page your page comes first`() = runTest {
        findChapterElsewhere.await(second, chapterId = 304)?.chapter?.id shouldBe 104
    }

    @Test
    fun `a chapter no other page has is offered nowhere`() = runTest {
        coEvery { getChaptersByMangaId.await(yours.id, any()) } returns chaptersOf(yours, 1..9)

        findChapterElsewhere.await(yours, chapterId = 109).shouldBeNull()
    }

    @Test
    fun `a chapter that's gone is offered nowhere`() = runTest {
        findChapterElsewhere.await(yours, chapterId = 999).shouldBeNull()
    }

    @Test
    fun `an error looking for it doesn't hide the one that kept the chapter from opening`() = runTest {
        coEvery { getChaptersByMangaId.await(first.id, any()) } throws IOException("database")

        findChapterElsewhere.await(yours, chapterId = 103).shouldBeNull()
    }

    @Test
    fun `leaving the reader stops the search`() = runTest {
        coEvery { linkStore.awaitLinks() } throws CancellationException()

        shouldThrow<CancellationException> { findChapterElsewhere.await(yours, chapterId = 103) }
    }

    companion object {
        private val SAVED_AT = Instant.fromEpochMilliseconds(1)
    }
}
