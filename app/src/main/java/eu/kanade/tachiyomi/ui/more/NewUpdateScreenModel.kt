package eu.kanade.tachiyomi.ui.more

import android.os.Build
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import eu.kanade.domain.base.BasePreferences
import eu.kanade.tachiyomi.data.updater.AppUpdate
import eu.kanade.tachiyomi.data.updater.AppUpdateDownloader
import eu.kanade.tachiyomi.data.updater.AppUpdateInstaller
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat

@AssistedInject
class NewUpdateScreenModel(
    @Assisted private val versionName: String,
    @Assisted changelogInfo: String,
    @Assisted private val downloadLink: String,
    @Assisted private val profileLink: String?,
    private val downloader: AppUpdateDownloader,
    private val installer: AppUpdateInstaller,
    private val preferences: BasePreferences,
) : ViewModel() {

    val state: StateFlow<NewUpdateScreenModel.State>
        field = MutableStateFlow<NewUpdateScreenModel.State>(State(changelogInfo = changelogInfo))

    @AssistedFactory
    @ManualViewModelAssistedFactoryKey
    @ContributesIntoMap(AppScope::class)
    interface Factory : ManualViewModelAssistedFactory {
        fun create(
            versionName: String,
            changelogInfo: String,
            downloadLink: String,
            profileLink: String?,
        ): NewUpdateScreenModel
    }

    private var downloadedUpdate: AppUpdate? = null

    private var downloadJob: Job? = null
    private var installJob: Job? = null

    fun startDownload() {
        if (downloadJob?.isActive == true) return

        downloadJob = viewModelScope.launch {
            state.update { it.copy(downloadProgress = 0, stage = Stage.Downloading) }
            try {
                downloadedUpdate = downloader.download(
                    version = versionName,
                    apkLink = downloadLink,
                    profileLink = profileLink.takeIf { Build.VERSION.SDK_INT >= Build.VERSION_CODES.S },
                    onProgress = { progress -> state.update { it.copy(downloadProgress = progress) } },
                )
                state.update { it.copy(downloadProgress = 100, stage = Stage.Downloaded) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e)
                setStage(Stage.Failed)
            }
        }
    }

    fun skipUpdate(versionName: String) {
        downloadJob?.cancel()
        preferences.skippedAppUpdate.set(versionName)
    }

    fun installUpdate() {
        val appUpdate = downloadedUpdate ?: return

        installJob?.cancel()
        installJob = viewModelScope.launch {
            val outcome = installer.install(appUpdate) { isWaitingForUser ->
                // Android doesn't tell when its confirmation is left unanswered, so allow installing again
                setStage(if (isWaitingForUser) Stage.Downloaded else Stage.Installing)
            }
            when (outcome) {
                // Android is about to close the app
                AppUpdateInstaller.Outcome.Installed -> Unit
                AppUpdateInstaller.Outcome.Cancelled -> setStage(Stage.Downloaded)
                AppUpdateInstaller.Outcome.StoppedByPlayProtect,
                AppUpdateInstaller.Outcome.Failed,
                -> setStage(Stage.InstallFailed)
            }
        }
    }

    private fun setStage(stage: Stage) {
        state.update { it.copy(stage = stage) }
    }

    @Immutable
    data class State(
        val changelogInfo: String,
        val downloadProgress: Int = 0,
        val stage: Stage = Stage.Available,
    )

    enum class Stage {
        Available,
        Downloading,
        Downloaded,
        Failed,
        Installing,
        InstallFailed,
    }
}
