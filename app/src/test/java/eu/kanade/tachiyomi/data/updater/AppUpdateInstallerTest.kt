package eu.kanade.tachiyomi.data.updater

import android.content.pm.PackageInstaller
import eu.kanade.tachiyomi.data.updater.AppUpdateInstaller.Outcome
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

class AppUpdateInstallerTest {

    @Test
    fun `A cancel isn't a failure`() {
        val status = PackageInstaller.STATUS_FAILURE_ABORTED

        outcomeOf(status, "INSTALL_FAILED_ABORTED: User rejected permissions") shouldBe Outcome.Cancelled
        outcomeOf(status, null) shouldBe Outcome.Cancelled
    }

    @Test
    fun `Play Protect stopping it is told apart from a cancel`() {
        val message = "INSTALL_FAILED_VERIFICATION_FAILURE: Install not allowed"

        outcomeOf(PackageInstaller.STATUS_FAILURE_ABORTED, message) shouldBe Outcome.StoppedByPlayProtect
    }

    @Test
    fun `Any other status is a failure`() {
        val statuses = listOf(
            PackageInstaller.STATUS_FAILURE,
            PackageInstaller.STATUS_FAILURE_BLOCKED,
            PackageInstaller.STATUS_FAILURE_INVALID,
            PackageInstaller.STATUS_FAILURE_CONFLICT,
            PackageInstaller.STATUS_FAILURE_STORAGE,
            PackageInstaller.STATUS_FAILURE_INCOMPATIBLE,
        )

        statuses.map { outcomeOf(it, null) }.distinct() shouldBe listOf(Outcome.Failed)
        outcomeOf(PackageInstaller.STATUS_SUCCESS, null) shouldBe Outcome.Installed
    }

    @Test
    fun `A failure with the profile is retried once without it`() = runTest {
        attemptsWhen(hasProfile = true, Outcome.Failed, Outcome.Installed) shouldBe
            (listOf(true, false) to Outcome.Installed)
        attemptsWhen(hasProfile = true, Outcome.Failed, Outcome.Failed) shouldBe
            (listOf(true, false) to Outcome.Failed)
    }

    @Test
    fun `A failure without the profile isn't retried`() = runTest {
        attemptsWhen(hasProfile = false, Outcome.Failed) shouldBe (listOf(false) to Outcome.Failed)
    }

    @Test
    fun `Nothing but a failure is retried`() = runTest {
        listOf(Outcome.Installed, Outcome.Cancelled, Outcome.StoppedByPlayProtect).forEach { outcome ->
            attemptsWhen(hasProfile = true, outcome) shouldBe (listOf(true) to outcome)
        }
    }

    private suspend fun attemptsWhen(
        hasProfile: Boolean,
        vararg outcomes: Outcome,
    ): Pair<List<Boolean>, Outcome> {
        val attempts = mutableListOf<Boolean>()
        val outcome = installWithFallback(hasProfile) { withProfile ->
            attempts += withProfile
            outcomes[attempts.lastIndex]
        }
        return attempts to outcome
    }
}
