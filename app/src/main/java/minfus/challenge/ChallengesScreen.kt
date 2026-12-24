package minfus.challenge

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.result.ResultEffect
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.components.AppBar
import eu.kanade.tachiyomi.ui.webview.CloudflareClearedEvent
import mihon.core.navigation.LocalNavigator
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Verified
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.ScrollbarLazyColumn
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.LoadingScreen

/** Goes through the challenges that left works out of the library update, one after another. */
@Composable
fun ChallengesScreen() {
    val navigator = LocalNavigator.current
    val viewModel = metroViewModel<ChallengesViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()

    val open = { source: ChallengesViewModel.ChallengedSource ->
        viewModel.onOpened()
        navigator.openChallenge(source.url, source.name, source.id)
    }
    LaunchedEffect(state.toOpen) { state.toOpen?.let(open) }
    ResultEffect<CloudflareClearedEvent> { event -> event.sourceId?.let(viewModel::onCleared) }

    Scaffold(
        topBar = { scrollBehavior ->
            AppBar(
                title = stringResource(MR.strings.challenges),
                navigateUp = navigator::pop,
                scrollBehavior = scrollBehavior,
            )
        },
    ) { contentPadding ->
        val sources = state.sources
        when {
            sources == null -> LoadingScreen(Modifier.padding(contentPadding))
            sources.isEmpty() -> EmptyScreen(
                stringRes = MR.strings.challenges_none,
                modifier = Modifier.padding(contentPadding),
            )
            else -> ScrollbarLazyColumn(contentPadding = contentPadding) {
                item(key = "hint") {
                    Text(
                        text = stringResource(MR.strings.challenges_hint),
                        modifier = Modifier.padding(MaterialTheme.padding.medium),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                items(items = sources, key = { it.id }) { source ->
                    ListItem(
                        trailingContent = {
                            if (source.isCleared) {
                                Icon(
                                    imageVector = MaterialSymbols.Rounded.Verified,
                                    contentDescription = stringResource(MR.strings.challenges_cleared),
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            } else {
                                TextButton(onClick = { open(source) }) {
                                    Text(stringResource(MR.strings.cloudflare_verify))
                                }
                            }
                        },
                        content = { Text(source.name) },
                    )
                }
            }
        }
    }
}
