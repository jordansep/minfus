package eu.kanade.tachiyomi.data.updater

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInstaller
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.content.IntentSanitizer
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.util.system.getParcelableExtraCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import java.io.File

@Inject
class AppUpdateInstaller(private val context: Context) {

    private val packageInstaller = context.packageManager.packageInstaller

    /**
     * Installs [update], without its profile if Android rejects them together. Cancelling abandons the install.
     *
     * @param onWaitingForUser called with true once Android's confirmation is on screen. Leaving it unanswered
     * reports nothing, so this may never return after that.
     */
    suspend fun install(update: AppUpdate, onWaitingForUser: (Boolean) -> Unit): Outcome {
        return installWithFallback(hasProfile = update.profile != null) { withProfile ->
            onWaitingForUser(false)
            installOnce(
                apk = update.apk,
                profile = update.profile.takeIf { withProfile },
                onWaitingForUser = { onWaitingForUser(true) },
            )
        }
    }

    private suspend fun installOnce(apk: File, profile: File?, onWaitingForUser: () -> Unit): Outcome {
        val statuses = Channel<Intent>(Channel.UNLIMITED)
        val statusReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                val _ = statuses.trySend(intent)
            }
        }
        ContextCompat.registerReceiver(
            context,
            statusReceiver,
            IntentFilter(INSTALL_ACTION),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )

        var sessionId = -1
        try {
            withContext(Dispatchers.IO) {
                abandonEarlierSessions()
                sessionId = createSession(size = apk.length() + (profile?.length() ?: 0))
                packageInstaller.openSession(sessionId).use { session ->
                    // Android pairs the two files by their names
                    session.write("base.apk", apk)
                    profile?.let { session.write("base.dm", it) }
                    ensureActive()
                    session.commitWithStatus(sessionId)
                }
            }

            for (intent in statuses) {
                if (intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1) != sessionId) continue

                val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
                if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                    showConfirmation(intent, sessionId)
                    onWaitingForUser()
                    continue
                }

                val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
                logcat(LogPriority.INFO) { "Update with profile: ${profile != null}, status $status: $message" }
                return outcomeOf(status, message)
            }
            return Outcome.Failed
        } catch (e: Exception) {
            // Fails when there's no session left to abandon
            val _ = runCatching { packageInstaller.abandonSession(sessionId) }
            if (e is CancellationException) throw e
            logcat(LogPriority.ERROR, e) { "Failed to install the update" }
            return Outcome.Failed
        } finally {
            context.unregisterReceiver(statusReceiver)
        }
    }

    /** Extension installs share this list, but their sessions don't name a package. */
    private fun abandonEarlierSessions() {
        packageInstaller.mySessions
            .filter { it.appPackageName == context.packageName }
            .forEach { session ->
                // Fails if it ended in the meantime
                val _ = runCatching { packageInstaller.abandonSession(session.sessionId) }
            }
    }

    private fun createSession(size: Long): Int {
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        params.setAppPackageName(context.packageName)
        params.setSize(size)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        return packageInstaller.createSession(params)
    }

    private fun PackageInstaller.Session.write(name: String, file: File) {
        file.inputStream().use { input ->
            openWrite(name, 0, file.length()).use { output ->
                input.copyTo(output)
                fsync(output)
            }
        }
    }

    @SuppressLint("RequestInstallPackagesPolicy")
    private fun PackageInstaller.Session.commitWithStatus(sessionId: Int) {
        val statusIntent = PendingIntent.getBroadcast(
            context,
            sessionId,
            Intent(INSTALL_ACTION).setPackage(context.packageName),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0,
        )
        commit(statusIntent.intentSender)
    }

    private fun showConfirmation(status: Intent, sessionId: Int) {
        val confirmation = checkNotNull(status.getParcelableExtraCompat<Intent>(Intent.EXTRA_INTENT)) {
            "The system installer asked for an action it didn't provide"
        }
        // The receiver isn't exported, but lint can't tell
        val sanitizedConfirmation = IntentSanitizer.Builder()
            .allowAction(confirmation.action!!)
            .allowExtra(PackageInstaller.EXTRA_SESSION_ID) { it == sessionId }
            .allowAnyComponent()
            .allowPackage { true }
            .build()
            .sanitizeByFiltering(confirmation)
        // Without clearing it, Android brings back an unanswered confirmation, which belongs to an abandoned session
        val flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        context.startActivity(sanitizedConfirmation.addFlags(flags))
    }

    enum class Outcome {
        Installed,
        Cancelled,
        StoppedByPlayProtect,
        Failed,
    }
}

internal fun outcomeOf(status: Int, message: String?): AppUpdateInstaller.Outcome {
    return when (status) {
        PackageInstaller.STATUS_SUCCESS -> AppUpdateInstaller.Outcome.Installed
        // Play Protect reports the same status as a cancel, so only the message tells them apart
        PackageInstaller.STATUS_FAILURE_ABORTED -> {
            if (message.orEmpty().startsWith("INSTALL_FAILED_VERIFICATION_FAILURE")) {
                AppUpdateInstaller.Outcome.StoppedByPlayProtect
            } else {
                AppUpdateInstaller.Outcome.Cancelled
            }
        }
        else -> AppUpdateInstaller.Outcome.Failed
    }
}

internal suspend fun installWithFallback(
    hasProfile: Boolean,
    install: suspend (withProfile: Boolean) -> AppUpdateInstaller.Outcome,
): AppUpdateInstaller.Outcome {
    val outcome = install(hasProfile)
    return if (hasProfile && outcome == AppUpdateInstaller.Outcome.Failed) install(false) else outcome
}

private const val INSTALL_ACTION = "AppUpdateInstaller.INSTALL_ACTION"
