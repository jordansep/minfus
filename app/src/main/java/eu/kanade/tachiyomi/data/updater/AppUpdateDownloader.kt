package eu.kanade.tachiyomi.data.updater

import android.content.Context
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.network.GET
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.network.ProgressListener
import eu.kanade.tachiyomi.network.awaitSuccess
import eu.kanade.tachiyomi.network.newCachelessCallWithProgress
import eu.kanade.tachiyomi.util.storage.saveTo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import logcat.LogPriority
import okhttp3.Call
import tachiyomi.core.common.util.system.logcat
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlin.time.Duration

/** The complete files of a downloaded update. The profile tells Android what to compile while installing. */
data class AppUpdate(val apk: File, val profile: File?)

@Inject
class AppUpdateDownloader(
    private val context: Context,
    private val network: NetworkHelper,
) {

    suspend fun download(
        version: String,
        apkLink: String,
        profileLink: String?,
        onProgress: (Int) -> Unit,
    ): AppUpdate = withContext(Dispatchers.IO) {
        val directory = checkNotNull(context.externalCacheDir) { "No external storage" }
        directory.listFiles { file -> file.name.startsWith(FILE_PREFIX) }?.forEach { it.delete() }

        val apk = File(directory, "$FILE_PREFIX-$version.apk")
        // The shared client gives up on any call after 2 minutes, too little for the APK on a slow connection. Its
        // connect and read timeouts still end a stalled one.
        val apkClient = network.client.newBuilder()
            .callTimeout(Duration.ZERO)
            .build()
        apkClient
            .newCachelessCallWithProgress(GET(apkLink), PercentageListener(onProgress))
            .saveTo(apk)

        val profile = File(directory, "$FILE_PREFIX-$version.dm")
        AppUpdate(apk = apk, profile = profile.takeIf { profileLink != null && downloadProfile(profileLink, it) })
    }

    private suspend fun downloadProfile(link: String, file: File): Boolean {
        return try {
            network.client.newCall(GET(link)).saveTo(file)
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logcat(LogPriority.WARN, e) { "Updating without the profile" }
            false
        }
    }

    private suspend fun Call.saveTo(file: File) {
        // Cancelling doesn't stop a copy already running, so each download writes to a file of its own
        val partialFile = File.createTempFile(FILE_PREFIX, ".tmp", file.parentFile)
        try {
            awaitSuccess().body.source().saveTo(partialFile)
            currentCoroutineContext().ensureActive()
            Files.move(partialFile.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
        } finally {
            partialFile.delete()
        }
    }

    private class PercentageListener(private val onProgress: (Int) -> Unit) : ProgressListener {
        private var savedProgress = 0

        // Keep track of the last update sent to avoid updating the state too often.
        private var lastTick = 0L

        override fun update(bytesRead: Long, contentLength: Long, done: Boolean) {
            val progress = (100 * (bytesRead.toFloat() / contentLength)).toInt()
            val currentTime = System.currentTimeMillis()
            if (progress > savedProgress && currentTime - 200 > lastTick) {
                savedProgress = progress
                lastTick = currentTime
                onProgress(progress)
            }
        }
    }
}

private const val FILE_PREFIX = "update"
