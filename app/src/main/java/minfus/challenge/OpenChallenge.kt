package minfus.challenge

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation3.runtime.result.ResultEffect
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import eu.kanade.tachiyomi.network.CloudflareChallengeException
import eu.kanade.tachiyomi.network.cloudflareChallenge
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.ui.browse.source.browse.BrowseSourceViewModel
import eu.kanade.tachiyomi.ui.webview.CloudflareClearedEvent
import mihon.core.navigation.LocalNavigator
import mihon.core.navigation.Navigator
import mihon.core.navigation.WebViewRoute

/** Opens the page of a Cloudflare challenge, which sends a [CloudflareClearedEvent] once you complete it. */
fun Navigator.openChallenge(url: String, title: String?, sourceId: Long?) {
    push(WebViewRoute(url = url, initialTitle = title, sourceId = sourceId, isCloudflareChallenge = true))
}

/**
 * Opens the challenge that keeps [mangaList] from loading, once per visit, and loads the list again when you complete
 * it. Returns what opens it by hand after that.
 */
@Composable
fun browseChallengeOpener(
    viewModel: BrowseSourceViewModel,
    source: Source,
    mangaList: LazyPagingItems<*>,
): (CloudflareChallengeException) -> Unit {
    val navigator = LocalNavigator.current
    val openChallenge = { challenge: CloudflareChallengeException ->
        navigator.openChallenge(challenge.url, source.name, source.id)
    }

    val challenge = (mangaList.loadState.refresh as? LoadState.Error)?.error?.cloudflareChallenge
    LaunchedEffect(challenge) {
        if (challenge != null && viewModel.shouldOpenChallenge()) openChallenge(challenge)
    }
    ResultEffect<CloudflareClearedEvent> { mangaList.retry() }

    return openChallenge
}
