package minfus.browse

import android.content.Context
import coil3.imageLoader
import dev.zacsweers.metro.Inject
import eu.kanade.domain.source.service.SourcePreferences
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import minfus.covers.CoverDownloads
import minfus.covers.CoverPreload
import minfus.covers.CoverPreloader
import minfus.covers.downloadAhead
import minfus.covers.isOnFreeWifi
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.asMangaCover

/** While a source's popular works are on screen, gets its latest ones ready, and the popular ones for the next visit. */
@Inject
class PrepareListings(
    private val context: Context,
    private val browseListings: BrowseListings,
    private val coverDownloads: CoverDownloads,
    private val sourcePreferences: SourcePreferences,
) {

    suspend operator fun invoke(sourceId: Long, supportsLatest: Boolean) {
        val latest = if (supportsLatest) browseListings.prepareLatest(sourceId) else emptyList()
        val popular = browseListings.refreshPopular(sourceId)

        if (sourcePreferences.coverPreload.get() == CoverPreload.OFF) return
        downloadCovers(sourceId, latest.take(LATEST_COVERS) + popular.take(POPULAR_COVERS))
    }

    private suspend fun downloadCovers(sourceId: Long, works: List<Manga>) {
        for (batch in works.chunked(CoverPreloader.COVERS_AT_ONCE)) {
            coverDownloads.awaitRoom(sourceId)
            if (!context.isOnFreeWifi()) return
            coroutineScope {
                batch.map { async { context.imageLoader.downloadAhead(context, it.asMangaCover()) } }.awaitAll()
            }
        }
    }

    private companion object {
        // About one screen with three columns, as the latest works change too often to be worth more
        const val LATEST_COVERS = 12
        const val POPULAR_COVERS = 24
    }
}
