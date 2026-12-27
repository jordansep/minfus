package minfus.covers

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalContext
import androidx.paging.compose.LazyPagingItems
import coil3.ColorImage
import coil3.ImageLoader
import coil3.decode.DecodeResult
import coil3.decode.Decoder
import coil3.imageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import eu.kanade.tachiyomi.data.coil.MangaCoverFetcher
import eu.kanade.tachiyomi.util.system.activeNetworkState
import eu.kanade.tachiyomi.util.system.connectivityManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import mihon.app.di.appGraph
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.MangaCover
import tachiyomi.domain.manga.model.asMangaCover
import tachiyomi.presentation.core.util.collectAsState

/**
 * Downloads the covers after the ones on screen, as many as the user chose, so they're ready when scrolled to.
 *
 * @param visibleItems the indexes of the items on screen.
 */
@Composable
fun PreloadCovers(mangaList: LazyPagingItems<StateFlow<Manga>>, visibleItems: () -> List<Int>) {
    val context = LocalContext.current
    val level by remember { context.appGraph.sourcePreferences.coverPreload }.collectAsState()
    LaunchedEffect(mangaList, level) {
        if (level == CoverPreload.OFF) return@LaunchedEffect
        val downloads = context.appGraph.coverDownloads
        val sourceId = snapshotFlow { mangaList.itemSnapshotList.items.firstOrNull()?.value?.source }
            .filterNotNull()
            .first()
        val preloader = CoverPreloader(
            hasRoom = { downloads.hasRoom(sourceId) && context.isOnFreeWifi() },
            download = { context.imageLoader.downloadAhead(context, it) },
        )
        val nextCovers = snapshotFlow {
            // A list's header shifts the indexes by one, which only skips a cover that is about to be asked for anyway
            level.itemsAfter(visibleItems())
                .filter { it < mangaList.itemCount }
                .mapNotNull { mangaList.peek(it)?.value?.asMangaCover() }
        }
        // Conflated rather than cancelled, as a cover that is half downloaded is worth finishing
        nextCovers.combine(downloads.hasRoomAsFlow(sourceId)) { covers, _ -> covers }
            .conflate()
            .collect { withContext(Dispatchers.IO) { preloader.preload(it) } }
    }
}

/** Downloads covers a few at a time for as long as there's room, trying each one once. */
class CoverPreloader(
    private val hasRoom: () -> Boolean,
    private val download: suspend (MangaCover) -> Unit,
) {

    private val triedUrls = mutableSetOf<String>()

    suspend fun preload(covers: List<MangaCover>) {
        val untried = covers.filter { it.url != null && it.url !in triedUrls }
        for (batch in untried.chunked(COVERS_AT_ONCE)) {
            if (!hasRoom()) return
            triedUrls += batch.mapNotNull { it.url }
            coroutineScope {
                batch.map { async { download(it) } }.awaitAll()
            }
        }
    }

    companion object {
        // Leaves most of OkHttp's five requests per host for the covers on screen
        const val COVERS_AT_ONCE = 2
    }
}

/** Whether the network is a Wi-Fi without a data limit, unlike the one a phone shares from its mobile data. */
internal fun Context.isOnFreeWifi(): Boolean {
    return activeNetworkState().isWifi && !connectivityManager.isActiveNetworkMetered
}

internal suspend fun ImageLoader.downloadAhead(context: Context, cover: MangaCover) {
    val request = ImageRequest.Builder(context)
        .data(cover)
        .memoryCachePolicy(CachePolicy.DISABLED)
        .decoderFactory(SkipDecoding)
        .apply { extras[MangaCoverFetcher.IS_AHEAD_KEY] = true }
        .build()
    val _ = execute(request)
}

/** Leaves a cover on disk without spending processor on an image nobody sees yet. */
private val SkipDecoding = Decoder.Factory { _, _, _ ->
    Decoder { DecodeResult(image = ColorImage(), isSampled = false) }
}
