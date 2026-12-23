package eu.kanade.tachiyomi.ui.browse.source.globalsearch

import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.network.CloudflareChallengeException
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.model.FilterList
import eu.kanade.tachiyomi.source.model.MangasPage
import io.kotest.matchers.types.shouldBeInstanceOf
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tachiyomi.domain.manga.interactor.NetworkToLocalManga
import tachiyomi.domain.manga.model.Manga
import kotlin.time.Duration.Companion.milliseconds

class SearchViewModelTest {

    private val challenge = CloudflareChallengeException(url = "https://source.com", message = "Verify")
    private val noResults = MangasPage(emptyList(), hasNextPage = false)
    private val challenged = source(1)
    private val working = source(2)

    private val sourcePreferences = mockk<SourcePreferences> {
        every { enabledLanguages.get() } returns setOf("en")
        every { disabledSources.get() } returns emptySet()
        every { pinnedSources.get() } returns emptySet()
        every { globalSearchFilterState.changes() } returns flowOf(false)
    }

    private fun source(sourceId: Long) = mockk<Source> {
        every { id } returns sourceId
        every { name } returns "Source $sourceId"
        @Suppress("DEPRECATION")
        every { lang } returns "en"
        every { language } returns "en"
        every { getFilterList() } returns FilterList()
        coEvery { getSearchManga(any(), any(), any()) } returns noResults
    }

    private inner class TestSearchViewModel : SearchViewModel(
        sourcePreferences = sourcePreferences,
        sourceManager = mockk(),
        extensionManager = mockk(),
        networkToLocalManga = mockk<NetworkToLocalManga> {
            coEvery { this@mockk.invoke(any<List<Manga>>()) } returns emptyList()
        },
        getManga = mockk(),
        preferences = sourcePreferences,
    ) {
        override suspend fun getEnabledSources() = listOf(challenged, working)
    }

    private suspend fun SearchViewModel.searchAndWait(query: String) {
        updateSearchQuery(query)
        search()
        awaitResults()
    }

    private suspend fun SearchViewModel.awaitResults() {
        val _ = state.first { it.items.size == 2 && it.progress == it.total }
    }

    @BeforeEach
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterEach
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `retrying searches the failed source alone`() = runTest {
        coEvery { challenged.getSearchManga(any(), any(), any()) } throws challenge andThen noResults
        val viewModel = TestSearchViewModel()
        viewModel.searchAndWait("one")
        viewModel.state.value.items[challenged].shouldBeInstanceOf<SearchItemResult.Error>()

        viewModel.retry(1)
        viewModel.awaitResults()

        viewModel.state.value.items[challenged].shouldBeInstanceOf<SearchItemResult.Success>()
        coVerify(exactly = 1) { val _ = working.getSearchManga(any(), any(), any()) }
    }

    @Test
    fun `a source that didn't fail isn't searched again`() = runTest {
        val viewModel = TestSearchViewModel()
        viewModel.searchAndWait("one")

        viewModel.retry(2)
        viewModel.awaitResults()

        coVerify(exactly = 1) { val _ = working.getSearchManga(any(), any(), any()) }
    }

    @Test
    fun `a late retry doesn't replace the results of a newer search`() = runTest {
        val lateAnswer = CompletableDeferred<MangasPage>()
        coEvery { challenged.getSearchManga(any(), "one", any()) } throws challenge coAndThen { lateAnswer.await() }
        coEvery { challenged.getSearchManga(any(), "two", any()) } throws challenge
        val viewModel = TestSearchViewModel()
        viewModel.searchAndWait("one")

        viewModel.retry(1)
        viewModel.searchAndWait("two")
        lateAnswer.complete(noResults)
        // On a real clock, for the late answer to arrive
        withContext(Dispatchers.Default) { delay(300.milliseconds) }

        viewModel.state.value.items[challenged].shouldBeInstanceOf<SearchItemResult.Error>()
    }
}
