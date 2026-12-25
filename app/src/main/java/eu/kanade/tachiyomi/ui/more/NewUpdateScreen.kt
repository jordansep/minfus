package eu.kanade.tachiyomi.ui.more

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import eu.kanade.presentation.more.NewUpdateScreen
import eu.kanade.tachiyomi.util.system.openInBrowser
import mihon.core.navigation.LocalNavigator

@Composable
fun NewUpdateScreen(
    versionName: String,
    changelogInfo: String,
    releaseLink: String,
    downloadLink: String,
    profileLink: String?,
) {
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val viewModel =
        assistedMetroViewModel<NewUpdateScreenModel, NewUpdateScreenModel.Factory> {
            create(
                versionName = versionName,
                changelogInfo = changelogInfo,
                downloadLink = downloadLink,
                profileLink = profileLink,
            )
        }

    val state by viewModel.state.collectAsState()

    NewUpdateScreen(
        versionName = versionName,
        stage = state.stage,
        downloadProgress = { state.downloadProgress },
        changelogInfo = state.changelogInfo,
        onOpenInBrowser = { context.openInBrowser(releaseLink) },
        onAcceptUpdate = {
            when (state.stage) {
                NewUpdateScreenModel.Stage.Available, NewUpdateScreenModel.Stage.Failed -> viewModel.startDownload()
                NewUpdateScreenModel.Stage.Downloaded, NewUpdateScreenModel.Stage.InstallFailed ->
                    viewModel.installUpdate()
                NewUpdateScreenModel.Stage.Downloading, NewUpdateScreenModel.Stage.Installing -> Unit
            }
        },
        onRejectUpdate = navigator::pop,
        onSkipUpdate = {
            viewModel.skipUpdate(versionName)
            navigator.pop()
        },
    )
}
