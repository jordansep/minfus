package eu.kanade.tachiyomi.ui.more

import eu.kanade.tachiyomi.data.updater.AppUpdate
import eu.kanade.tachiyomi.data.updater.AppUpdateDownloader
import eu.kanade.tachiyomi.data.updater.AppUpdateInstaller
import eu.kanade.tachiyomi.data.updater.AppUpdateInstaller.Outcome
import eu.kanade.tachiyomi.ui.more.NewUpdateScreenModel.Stage
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.io.File

class NewUpdateScreenModelTest {

    private val update = AppUpdate(apk = File("update-r2.apk"), profile = null)
    private val downloader = mockk<AppUpdateDownloader> {
        coEvery { download(any(), any(), any(), any()) } returns update
    }
    private val installer = mockk<AppUpdateInstaller>()

    @BeforeEach
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterEach
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `An unanswered confirmation lets the user install again without downloading`() {
        var abandonedInstalls = 0
        coEvery { installer.install(any(), any()) } coAnswers {
            secondArg<(Boolean) -> Unit>().invoke(true)
            try {
                awaitCancellation()
            } finally {
                abandonedInstalls++
            }
        }
        val viewModel = downloadedViewModel()

        viewModel.installUpdate()
        viewModel.state.value.stage shouldBe Stage.Downloaded
        viewModel.installUpdate()

        abandonedInstalls shouldBe 1
        coVerify(exactly = 2) { val _ = installer.install(update, any()) }
        coVerify(exactly = 1) { val _ = downloader.download(any(), any(), any(), any()) }
    }

    @Test
    fun `Only a failure is shown as one`() {
        stageAfter(Outcome.Cancelled) shouldBe Stage.Downloaded
        stageAfter(Outcome.StoppedByPlayProtect) shouldBe Stage.InstallFailed
        stageAfter(Outcome.Failed) shouldBe Stage.InstallFailed
    }

    private fun stageAfter(outcome: Outcome): Stage {
        coEvery { installer.install(any(), any()) } returns outcome
        return downloadedViewModel().apply { installUpdate() }.state.value.stage
    }

    private fun downloadedViewModel(): NewUpdateScreenModel {
        return NewUpdateScreenModel(
            versionName = "r2",
            changelogInfo = "",
            downloadLink = "apk",
            profileLink = null,
            downloader = downloader,
            installer = installer,
            preferences = mockk(),
        ).apply { startDownload() }
    }
}
