package minfus.linked

import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.manga.model.Manga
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

    companion object {
        private const val WORK_ID = 100L
        private val SAVED_AT = Instant.fromEpochMilliseconds(1)
    }
}
