package eu.kanade.tachiyomi.ui.webview

import android.content.Context
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.source.online.HttpSource
import eu.kanade.tachiyomi.util.system.openInBrowser
import eu.kanade.tachiyomi.util.system.startActivityOrToast
import eu.kanade.tachiyomi.util.system.toShareIntent
import eu.kanade.tachiyomi.util.system.toWebViewHeaders
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import logcat.LogPriority
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.source.service.SourceManager

@AssistedInject
class WebViewViewModel(
    @Assisted val sourceId: Long?,
    @Assisted url: String,
    private val sourceManager: SourceManager,
    private val network: NetworkHelper,
) : ViewModel() {

    @AssistedFactory
    @ManualViewModelAssistedFactoryKey
    @ContributesIntoMap(AppScope::class)
    interface Factory : ManualViewModelAssistedFactory {
        fun create(sourceId: Long?, url: String): WebViewViewModel
    }

    /** Null until the source it belongs to has been resolved. */
    val headers: StateFlow<Map<String, String>?>
        field = MutableStateFlow<Map<String, String>?>(null)

    private val initialUrl = url.toHttpUrlOrNull()

    // A rejected clearance can still be around, so only a different one counts
    private var knownClearance = clearance()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            val source = sourceId?.let { sourceManager.get(it) as? HttpSource }
            headers.value = try {
                source?.headers?.toWebViewHeaders().orEmpty()
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e) { "Failed to build headers" }
                emptyMap()
            }
        }
    }

    fun shareWebpage(context: Context, url: String) {
        context.startActivityOrToast(url.toUri().toShareIntent(context, type = "text/plain"))
    }

    fun openInBrowser(context: Context, url: String) {
        context.openInBrowser(url, forceDefaultBrowser = true)
    }

    fun clearCookies(url: String) {
        url.toHttpUrlOrNull()?.let {
            val cleared = network.cookieJar.remove(it)
            logcat { "Cleared $cleared cookies for: $url" }
        }
    }

    /**
     * Returns whether the site handed out a new Cloudflare clearance since the last call.
     */
    fun consumeNewClearance(): Boolean {
        val clearance = clearance()
        if (clearance.isNullOrBlank() || clearance == knownClearance) return false
        knownClearance = clearance
        initialUrl?.let { network.onCloudflareCleared(it.host) }
        return true
    }

    private fun clearance(): String? = initialUrl?.let(network.cookieJar::getCloudflareClearance)

    fun defaultUserAgentProvider() = network.defaultUserAgentProvider()
}
