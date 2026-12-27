package minfus.linked

import eu.kanade.domain.manga.interactor.UpdateManga
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.ui.browse.source.browse.BrowseSourceViewModel
import io.kotest.matchers.shouldBe
import io.mockk.MockKVerificationScope
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.manga.model.Manga

@OptIn(ExperimentalCoroutinesApi::class)
class AddFromBrowseTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private val manga = Manga.create().copy(id = 1, source = 2, url = "/hero", title = "The Hero")
    private val work = FollowedWork(listOf(aniListWork(1, "The Hero")))
    private val addition = ListedAddition(manga, ListLink(work, hasFetchedChapters = true), needsConfirmation = true)

    private val addListedWork = mockk<AddListedWork> {
        val match = TitleMatch.Followed(work, isFirm = false)
        val fetchedPage = FetchedPage(manga, hasChapters = true)
        coEvery { match(manga) } returns match
        coEvery { fetchPage(manga) } returns fetchedPage
        every { prepare(manga, match, fetchedPage) } returns addition
        coEvery { link(any(), any()) } returns Unit
    }
    private val updateManga = mockk<UpdateManga>()

    private fun viewModel() = BrowseSourceViewModel(
        sourceId = 2,
        listingQuery = null,
        appScope = CoroutineScope(dispatcher),
        sourceManager = mockk(relaxed = true),
        sourcePreferences = SourcePreferences(InMemoryPreferenceStore()),
        libraryPreferences = LibraryPreferences(InMemoryPreferenceStore()),
        coverCache = mockk(),
        browseListings = mockk(),
        prepareListings = mockk(),
        getDuplicateLibraryManga = mockk { coEvery { this@mockk.invoke(manga) } returns emptyList() },
        getCategories = mockk { every { subscribe() } returns flowOf(emptyList()) },
        setMangaCategories = mockk(relaxed = true),
        setMangaDefaultChapterFlags = mockk(relaxed = true),
        getManga = mockk(),
        updateManga = updateManga,
        addTracks = mockk(relaxed = true),
        addListedWork = addListedWork,
        getIncognitoState = mockk(relaxed = true),
    )

    private suspend fun BrowseSourceViewModel.awaitQuestion(): ListedAddition {
        startAdding(manga)
        val dialog = state.first { it.dialog is BrowseSourceViewModel.Dialog.ConfirmListedWork }.dialog
        return (dialog as BrowseSourceViewModel.Dialog.ConfirmListedWork).addition
    }

    private fun verifyAdded() = awaitOnce {
        updateManga.await(match { it.id == manga.id && it.favoriteAt != null })
    }

    // With exactly, MockK waits the whole timeout even once the count is met
    private fun awaitOnce(call: suspend MockKVerificationScope.() -> Unit) {
        coVerify(timeout = 5_000, atLeast = 1, verifyBlock = call)
        coVerify(exactly = 1, verifyBlock = call)
    }

    @BeforeEach
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterEach
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `answering no adds the work without linking it`() = runTest(dispatcher) {
        coEvery { updateManga.await(any()) } returns true
        val viewModel = viewModel()

        viewModel.awaitQuestion() shouldBe addition
        coVerify(exactly = 0) { updateManga.await(any()) }
        viewModel.answerListedWork(addition, listLink = null)

        verifyAdded()
        coVerify(exactly = 0) { addListedWork.link(any(), any()) }
    }

    @Test
    fun `answering yes links the work once it's added`() = runTest(dispatcher) {
        coEvery { updateManga.await(any()) } returns true
        val viewModel = viewModel()

        viewModel.answerListedWork(viewModel.awaitQuestion(), addition.link)

        verifyAdded()
        awaitOnce { addListedWork.link(manga, addition.link) }
    }

    @Test
    fun `a work that couldn't be added isn't linked`() = runTest(dispatcher) {
        coEvery { updateManga.await(any()) } returns false
        val viewModel = viewModel()

        viewModel.answerListedWork(viewModel.awaitQuestion(), addition.link)

        verifyAdded()
        coVerify(exactly = 0) { addListedWork.link(any(), any()) }
    }
}
