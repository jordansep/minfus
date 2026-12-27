package minfus.browse

import android.content.Context
import androidx.paging.PagingSource
import androidx.paging.PagingState
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.source.model.FilterList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import minfus.linked.JsonFile
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.source.interactor.GetRemoteManga
import tachiyomi.domain.source.repository.SourcePagingSource
import tachiyomi.source.local.LocalSource
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

private typealias ListingPage = PagingSource.LoadResult.Page<Long, Manga>

/** The first page of a source's popular works. The works themselves are read from the database. */
@Serializable
private data class SavedPage(val mangaIds: List<Long>, val nextKey: Long?, val savedAt: Instant)

/**
 * Gives a source's listings with their first page ready when possible: the popular one as it was saved on an earlier
 * visit, and the latest one if [prepareLatest] just requested it.
 */
@SingleIn(AppScope::class)
class BrowseListings(
    private val context: Context,
    private val json: Json,
    private val getRemoteManga: GetRemoteManga,
    private val getManga: GetManga,
    private val clock: Clock,
) {

    @Inject
    constructor(
        context: Context,
        json: Json,
        getRemoteManga: GetRemoteManga,
        getManga: GetManga,
    ) : this(context, json, getRemoteManga, getManga, Clock.System)

    private class PreparedPage(val page: ListingPage, val preparedAt: Instant)

    private class LatestSlot {
        // Held while the page is requested, so opening the listing meanwhile waits for it instead of asking twice
        val mutex = Mutex()
        var prepared: PreparedPage? = null
    }

    private val latestSlots = ConcurrentHashMap<Long, LatestSlot>()

    fun pagingSource(sourceId: Long, query: String, filters: FilterList): SourcePagingSource {
        val remote = getRemoteManga(sourceId, query, filters)
        return when {
            // Its works are already on the phone, and can change at any time
            sourceId == LocalSource.ID -> remote
            query == GetRemoteManga.QUERY_POPULAR -> ReadyFirstPageSource(
                remote = remote,
                readyPage = { savedPopular(sourceId) },
                onFirstPageLoaded = { savePopular(sourceId, it) },
            )
            query == GetRemoteManga.QUERY_LATEST -> ReadyFirstPageSource(
                remote = remote,
                readyPage = { takeLatest(sourceId) },
            )
            else -> remote
        }
    }

    /** Requests the first page of the latest works for when they're opened, and returns its works. */
    suspend fun prepareLatest(sourceId: Long): List<Manga> {
        if (sourceId == LocalSource.ID) return emptyList()
        val slot = latestSlot(sourceId)
        return slot.mutex.withLock {
            val page = requestFirstPage(sourceId, GetRemoteManga.QUERY_LATEST) ?: return emptyList()
            slot.prepared = PreparedPage(page, clock.now())
            page.data
        }
    }

    /** Requests the saved popular works again if they're getting old, for the next visit, and returns them. */
    suspend fun refreshPopular(sourceId: Long): List<Manga> {
        if (sourceId == LocalSource.ID) return emptyList()
        savedPopular(sourceId, maxAge = POPULAR_REFRESH_AGE)?.let { return it.data }
        val page = requestFirstPage(sourceId, GetRemoteManga.QUERY_POPULAR) ?: return emptyList()
        savePopular(sourceId, page)
        return page.data
    }

    /** Drops what's ready for a source, as its settings may change what it lists. */
    suspend fun forget(sourceId: Long) {
        val slot = latestSlot(sourceId)
        slot.mutex.withLock { slot.prepared = null }
        withContext(Dispatchers.IO) { popularFile(sourceId).delete() }
    }

    private suspend fun takeLatest(sourceId: Long): ListingPage? {
        val slot = latestSlot(sourceId)
        return slot.mutex.withLock {
            slot.prepared
                ?.takeIf { it.preparedAt.isWithin(LATEST_MAX_AGE) }
                ?.page
                .also { slot.prepared = null }
        }
    }

    private suspend fun savedPopular(sourceId: Long, maxAge: Duration = POPULAR_MAX_AGE): ListingPage? {
        val saved = withContext(Dispatchers.IO) { popularJson(sourceId).read() } ?: return null
        if (!saved.savedAt.isWithin(maxAge)) return null
        // One is missing after clearing the database
        val works = saved.mangaIds.map { getManga.await(it) ?: return null }
        return PagingSource.LoadResult.Page(data = works, prevKey = null, nextKey = saved.nextKey)
    }

    private suspend fun savePopular(sourceId: Long, page: ListingPage) {
        val saved = SavedPage(page.data.map { it.id }, page.nextKey, clock.now())
        withContext(Dispatchers.IO) { popularJson(sourceId).write(saved) }
    }

    private suspend fun requestFirstPage(sourceId: Long, query: String): ListingPage? {
        val firstPage = PagingSource.LoadParams.Refresh<Long>(key = null, loadSize = 1, placeholdersEnabled = false)
        return getRemoteManga(sourceId, query, FilterList()).load(firstPage) as? ListingPage
    }

    private fun latestSlot(sourceId: Long) = latestSlots.computeIfAbsent(sourceId) { LatestSlot() }

    private fun popularJson(sourceId: Long) = JsonFile(popularFile(sourceId), SavedPage.serializer(), json)

    private fun popularFile(sourceId: Long) = File(context.cacheDir, "popular_pages/$sourceId.json")

    private fun Instant.isWithin(maxAge: Duration) = clock.now() - this in Duration.ZERO..maxAge

    companion object {
        val POPULAR_REFRESH_AGE = 1.days
        val POPULAR_MAX_AGE = 7.days
        val LATEST_MAX_AGE = 5.minutes
    }
}

/** Starts with [readyPage] if there's one, and goes on with the pages of [remote]. */
private class ReadyFirstPageSource(
    private val remote: SourcePagingSource,
    private val readyPage: suspend () -> ListingPage?,
    private val onFirstPageLoaded: suspend (ListingPage) -> Unit = {},
) : SourcePagingSource() {

    // The works may have moved to another page since the first one was saved
    private val shownIds = mutableSetOf<Long>()

    override suspend fun load(params: LoadParams<Long>): LoadResult<Long, Manga> {
        val isFirstPage = params.key == null
        val ready = if (isFirstPage) readyPage() else null
        val result = ready ?: remote.load(params)
        if (result !is LoadResult.Page) return result

        if (isFirstPage && ready == null) onFirstPageLoaded(result)
        return result.copy(data = result.data.filter { shownIds.add(it.id) })
    }

    override fun getRefreshKey(state: PagingState<Long, Manga>): Long? = remote.getRefreshKey(state)
}
