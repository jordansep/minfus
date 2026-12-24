package minfus.linked

import eu.kanade.domain.base.BasePreferences
import eu.kanade.tachiyomi.data.download.DownloadCache
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.manga.interactor.GetMangaWithChapters
import tachiyomi.domain.manga.model.Manga
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Instant

class LinkedChaptersTest {

    private val work = Manga.create().copy(id = WORK_ID, source = 1L, url = "/work", favoriteAt = SAVED_AT)
    private val workRef = work.toPageRef()

    /** Linked pages' rows by id; a page's id is its position in [linkedPages] plus one. */
    private val pageRows = mutableMapOf<Long, Manga>()
    private var linkedPages = emptyList<LinkedPage>()

    /** How long reading the links file takes, so a call made before it's read has to wait for it. */
    private var linksReadDelay = 0L

    private val linkStore = mockk<LinkStore> {
        coEvery { awaitLinks() } coAnswers {
            delay(linksReadDelay)
            WorkLinks(linked = linkedPages)
        }
        coEvery { localMangaId(any()) } answers { pageId(firstArg()) }
    }

    private val linkedChapters = LinkedChapters(
        linkStore = linkStore,
        titleIndex = mockk(),
        linkedReading = mockk(),
        getManga = mockk<GetManga> { coEvery { await(any()) } answers { pageRows[firstArg()] } },
        getMangaWithChapters = mockk(),
        basePreferences = mockk(),
        downloadManager = mockk(),
        downloadCache = mockk(),
    )

    private fun pageId(linkedPage: LinkedPage) = linkedPages.indexOf(linkedPage) + 1L

    private fun linkPages(vararg sourceIds: Long, savedInLibrary: Set<Long> = emptySet()) {
        linkedPages = sourceIds.map { sourceId ->
            LinkedPage(page = PageRef(sourceId, "/page"), title = "Page $sourceId", work = workRef)
        }
        linkedPages.forEach { linkedPage ->
            val pageId = pageId(linkedPage)
            pageRows[pageId] = Manga.create().copy(
                id = pageId,
                source = linkedPage.page.sourceId,
                url = linkedPage.page.url,
                favoriteAt = SAVED_AT.takeIf { linkedPage.page.sourceId in savedInLibrary },
            )
        }
    }

    @Test
    fun `each linked page of the work gives one row to fetch`() = runTest {
        linkPages(10L, 20L)

        linkedChapters.linkedPagesToUpdate(work).map { it.source } shouldBe listOf(10L, 20L)
        coVerify(exactly = 2) { val _ = linkStore.localMangaId(any()) }
    }

    @Test
    fun `a linked page saved in the library isn't fetched again`() = runTest {
        linkPages(10L, 20L, savedInLibrary = setOf(20L))

        linkedChapters.linkedPagesToUpdate(work).map { it.source } shouldBe listOf(10L)
    }

    @Test
    fun `pages linked to another work aren't fetched`() = runTest {
        linkPages(10L)
        linkedPages = linkedPages + LinkedPage(PageRef(30L, "/other"), "Other", PageRef(1L, "/another-work"))

        linkedChapters.linkedPagesToUpdate(work).map { it.source } shouldBe listOf(10L)
    }

    @Test
    fun `a work without linked pages fetches nothing more`() = runTest {
        linkedChapters.linkedPagesToUpdate(work) shouldBe emptyList()
    }

    @Test
    fun `the links file is awaited when it's still unread`() = runTest {
        linkPages(10L)
        linksReadDelay = 1_000L

        linkedChapters.linkedPagesToUpdate(work).map { it.source } shouldBe listOf(10L)
        coVerify(exactly = 1) { val _ = linkStore.awaitLinks() }
    }

    /** How many times the chapters of your page were read, maybe from several threads at once. */
    private val workChapterReads = AtomicInteger()

    private fun numbered(upTo: Int, mangaId: Long, readUpTo: Int = 0) = (1..upTo).map {
        Chapter.create().copy(id = mangaId * 1000 + it, mangaId = mangaId, number = "$it", read = it <= readUpTo)
    }

    /** Your page read to 60, and linked pages on sources 10 (to 65) and 20 (to 63), with [failing] marked failing. */
    private fun chapterAheadWith(failing: Set<Long>): LinkedChapters {
        val pages = mapOf(10L to 65, 20L to 63).map { (sourceId, upTo) ->
            Manga.create().copy(id = sourceId, source = sourceId, url = "/page") to numbered(upTo, sourceId)
        }
        val workLinks = WorkLinks(
            linked = pages.map { (page, _) -> LinkedPage(page.toPageRef(), "Page", workRef) },
            failing = pages.map { (page, _) -> page.toPageRef() }.filter { it.sourceId in failing }.toSet(),
        )
        return LinkedChapters(
            linkStore = mockk { every { links } returns MutableStateFlow(workLinks) },
            titleIndex = mockk(),
            linkedReading = mockk { every { savedProgress(WORK_ID) } returns flowOf(60.0) },
            getManga = mockk {
                every { subscribe(WORK_ID) } returns flowOf(work)
                pages.forEach { (page, _) -> every { subscribe(page.url, page.source) } returns flowOf(page) }
            },
            getMangaWithChapters = mockk<GetMangaWithChapters> {
                coEvery { subscribe(WORK_ID, any()) } returns flow {
                    val _ = workChapterReads.incrementAndGet()
                    emit(work to numbered(60, WORK_ID, readUpTo = 60))
                }
                pages.forEach { (page, chapters) ->
                    coEvery { subscribe(page.id, true) } returns
                        flowOf(page to chapters)
                }
            },
            basePreferences = mockk<BasePreferences> { every { downloadedOnly.changes() } returns flowOf(false) },
            downloadManager = mockk(),
            downloadCache = mockk<DownloadCache> { every { changes } returns MutableStateFlow(Unit) },
        )
    }

    @Test
    fun `the furthest linked page opens after your progress`() = runTest {
        val chapter = chapterAheadWith(failing = emptySet()).chapterAhead(WORK_ID).first()

        chapter?.mangaId shouldBe 10L
        chapter?.chapterNumber shouldBe 61.0
    }

    @Test
    fun `a page whose last update failed gives way to the next furthest`() = runTest {
        chapterAheadWith(failing = setOf(10L)).chapterAhead(WORK_ID).first()?.mangaId shouldBe 20L
    }

    @Test
    fun `with every page ahead failing your page continues`() = runTest {
        chapterAheadWith(failing = setOf(10L, 20L)).chapterAhead(WORK_ID).first() shouldBe null
    }

    @Test
    fun `the chapters of your page are read once`() = runTest {
        val _ = chapterAheadWith(failing = emptySet()).chapterAhead(WORK_ID).first()

        workChapterReads.get() shouldBe 1
    }

    companion object {
        private const val WORK_ID = 100L
        private val SAVED_AT = Instant.fromEpochMilliseconds(1)
    }
}
