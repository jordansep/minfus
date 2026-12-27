package minfus.browse

import android.content.Context
import androidx.paging.PagingSource.LoadParams
import androidx.paging.PagingSource.LoadResult
import androidx.paging.PagingState
import eu.kanade.tachiyomi.source.model.FilterList
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.source.interactor.GetRemoteManga
import tachiyomi.domain.source.interactor.GetRemoteManga.Companion.QUERY_LATEST
import tachiyomi.domain.source.interactor.GetRemoteManga.Companion.QUERY_POPULAR
import tachiyomi.domain.source.repository.SourcePagingSource
import tachiyomi.source.local.LocalSource
import java.io.File
import java.io.IOException
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class BrowseListingsTest {

    @TempDir
    lateinit var directory: File

    private var now = Instant.parse("2026-12-27T12:00:00Z")

    /** The pages the site has for each listing. It doesn't answer for one that's missing. */
    private val pages = mutableMapOf(
        QUERY_POPULAR to listOf(listOf(1L, 2L), listOf(3L, 4L)),
        QUERY_LATEST to listOf(listOf(5L, 6L), listOf(7L, 8L)),
    )
    private val requests = mutableListOf<Pair<String, Long>>()
    private val missingWorks = mutableSetOf<Long>()

    /** What the site takes to answer, if it isn't right away. */
    private var answer: CompletableDeferred<Unit>? = null

    private val getRemoteManga = mockk<GetRemoteManga> {
        every { this@mockk.invoke(any(), any(), any()) } answers { SiteListing(secondArg()) }
    }
    private val getManga = mockk<GetManga> {
        coEvery { await(any()) } answers { firstArg<Long>().takeIf { it !in missingWorks }?.let(::work) }
    }

    @Test
    fun `popular works open from the last visit, even after a restart`() = runTest {
        listings().open(QUERY_POPULAR).ids() shouldContainExactly listOf(1, 2)
        requests.clear()

        listings().open(QUERY_POPULAR).ids() shouldContainExactly listOf(1, 2)

        requests.shouldBeEmpty()
    }

    @Test
    fun `the next pages come from the site, without the works already shown`() = runTest {
        listings().open(QUERY_POPULAR)
        pages[QUERY_POPULAR] = listOf(listOf(9L, 1L), listOf(2L, 3L))
        val source = listings().pagingSource(SOURCE, QUERY_POPULAR, FilterList())

        val firstPage = source.load(key = null).shouldBeInstanceOf<LoadResult.Page<Long, Manga>>()
        source.load(key = firstPage.nextKey).ids() shouldContainExactly listOf(3)
    }

    @Test
    fun `popular works are requested when the saved ones are too old or gone`() = runTest {
        listings().open(QUERY_POPULAR)
        requests.clear()

        missingWorks += 2L
        listings().open(QUERY_POPULAR)
        requests shouldContainExactly listOf(QUERY_POPULAR to 1L)

        missingWorks.clear()
        now += BrowseListings.POPULAR_MAX_AGE + 1.minutes
        listings().open(QUERY_POPULAR)
        requests.size shouldBe 2
    }

    @Test
    fun `a listing that fails isn't saved`() = runTest {
        val popular = pages.remove(QUERY_POPULAR)!!
        listings().open(QUERY_POPULAR).shouldBeInstanceOf<LoadResult.Error<Long, Manga>>()

        pages[QUERY_POPULAR] = popular
        listings().open(QUERY_POPULAR).ids() shouldContainExactly listOf(1, 2)
    }

    @Test
    fun `popular works are refreshed for the next visit only once a day`() = runTest {
        listings().open(QUERY_POPULAR)
        requests.clear()
        pages[QUERY_POPULAR] = listOf(listOf(9L, 1L))

        listings().refreshPopular(SOURCE).map { it.id } shouldContainExactly listOf(1, 2)
        requests.shouldBeEmpty()

        now += 1.days + 1.minutes
        listings().open(QUERY_POPULAR).ids() shouldContainExactly listOf(1, 2)
        listings().refreshPopular(SOURCE).map { it.id } shouldContainExactly listOf(9, 1)
        listings().open(QUERY_POPULAR).ids() shouldContainExactly listOf(9, 1)
    }

    @Test
    fun `a refresh that fails keeps the saved popular works`() = runTest {
        listings().open(QUERY_POPULAR)
        now += 2.days
        pages.remove(QUERY_POPULAR)

        listings().refreshPopular(SOURCE).shouldBeEmpty()

        listings().open(QUERY_POPULAR).ids() shouldContainExactly listOf(1, 2)
    }

    @Test
    fun `latest works that were prepared are used once`() = runTest {
        val listings = listings()
        listings.prepareLatest(SOURCE).map { it.id } shouldContainExactly listOf(5, 6)

        listings.open(QUERY_LATEST).ids() shouldContainExactly listOf(5, 6)
        requests.size shouldBe 1

        listings.open(QUERY_LATEST)
        requests.size shouldBe 2
    }

    @Test
    fun `latest works prepared a while ago are requested again`() = runTest {
        val listings = listings()
        val _ = listings.prepareLatest(SOURCE)
        now += BrowseListings.LATEST_MAX_AGE + 1.minutes

        listings.open(QUERY_LATEST)

        requests.size shouldBe 2
    }

    @Test
    fun `opening the latest works while they're prepared waits instead of asking twice`() = runTest {
        val listings = listings()
        val siteAnswer = CompletableDeferred<Unit>().also { answer = it }
        launch { val _ = listings.prepareLatest(SOURCE) }
        runCurrent()

        val opened = async { listings.open(QUERY_LATEST) }
        runCurrent()
        siteAnswer.complete(Unit)

        opened.await().ids() shouldContainExactly listOf(5, 6)
        requests.size shouldBe 1
    }

    @Test
    fun `latest works that couldn't be prepared are requested when opened`() = runTest {
        val listings = listings()
        val latest = pages.remove(QUERY_LATEST)!!
        listings.prepareLatest(SOURCE).shouldBeEmpty()

        pages[QUERY_LATEST] = latest
        listings.open(QUERY_LATEST).ids() shouldContainExactly listOf(5, 6)
    }

    @Test
    fun `changing the settings of a source drops what was ready`() = runTest {
        val listings = listings()
        listings.open(QUERY_POPULAR)
        val _ = listings.prepareLatest(SOURCE)
        requests.clear()

        listings.forget(SOURCE)

        listings.open(QUERY_POPULAR)
        listings.open(QUERY_LATEST)
        requests shouldContainExactly listOf(QUERY_POPULAR to 1L, QUERY_LATEST to 1L)
    }

    @Test
    fun `searches and the local source always load`() = runTest {
        repeat(2) {
            listings().pagingSource(LocalSource.ID, QUERY_POPULAR, FilterList()).load(key = null)
        }
        requests.size shouldBe 2

        pages["hero"] = listOf(listOf(1L))
        repeat(2) { listings().open("hero") }
        requests.size shouldBe 4
    }

    private fun listings(): BrowseListings {
        val context = mockk<Context> { every { cacheDir } returns directory }
        val clock = object : Clock {
            override fun now() = now
        }
        return BrowseListings(context, Json, getRemoteManga, getManga, clock)
    }

    @IgnorableReturnValue
    private suspend fun BrowseListings.open(query: String) = pagingSource(SOURCE, query, FilterList()).load(key = null)

    @IgnorableReturnValue
    private suspend fun SourcePagingSource.load(key: Long?): LoadResult<Long, Manga> {
        val params: LoadParams<Long> = if (key ==
            null
        ) {
            LoadParams.Refresh(null, 1, false)
        } else {
            LoadParams.Append(key, 1, false)
        }
        return load(params)
    }

    private fun LoadResult<Long, Manga>.ids(): List<Long> {
        return shouldBeInstanceOf<LoadResult.Page<Long, Manga>>().data.map { it.id }
    }

    private fun work(id: Long) = Manga.create().copy(id = id, source = SOURCE)

    private inner class SiteListing(private val query: String) : SourcePagingSource() {

        override suspend fun load(params: LoadParams<Long>): LoadResult<Long, Manga> {
            val number = params.key ?: 1
            requests += query to number
            answer?.await()
            val listing = pages[query] ?: return LoadResult.Error(IOException("No answer"))
            return LoadResult.Page(
                data = listing[number.toInt() - 1].map(::work),
                prevKey = null,
                nextKey = (number + 1).takeIf { it <= listing.size },
            )
        }

        override fun getRefreshKey(state: PagingState<Long, Manga>): Long? = null
    }

    private companion object {
        const val SOURCE = 7L
    }
}
