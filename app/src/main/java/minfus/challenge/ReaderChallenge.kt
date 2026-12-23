package minfus.challenge

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import eu.kanade.tachiyomi.network.cloudflareChallenge
import eu.kanade.tachiyomi.ui.webview.WebViewActivity
import kotlinx.coroutines.flow.first
import mihon.app.di.appGraph
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * What opens the Cloudflare challenge behind [error], or null when it's another kind of error. Completing it, here or
 * for anything else that failed on the same site, calls [onCleared].
 */
@Composable
fun readerChallengeOpener(error: Throwable?, sourceId: Long?, onCleared: () -> Unit): (() -> Unit)? {
    val challenge = error?.cloudflareChallenge ?: return null
    val context = LocalContext.current
    val currentOnCleared by rememberUpdatedState(onCleared)
    LaunchedEffect(challenge) {
        val challengedHost = challenge.url.toHttpUrlOrNull()?.host
        val _ = context.appGraph.networkHelper.clearedHosts.first { it == challengedHost }
        currentOnCleared()
    }
    return {
        context.startActivity(
            WebViewActivity.newIntent(context, challenge.url, sourceId, isCloudflareChallenge = true),
        )
    }
}
