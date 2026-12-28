package eu.kanade.tachiyomi.data.updater

import android.content.Context
import eu.kanade.tachiyomi.network.NetworkHelper
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldBeMonotonicallyIncreasing
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.asResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import okio.ForwardingSource
import okio.buffer
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.io.IOException
import kotlin.time.Duration.Companion.minutes

class AppUpdateDownloaderTest {

    @TempDir
    lateinit var directory: File

    private val progress = mutableListOf<Int>()
    private val callTimeouts = mutableMapOf<String, Long>()

    @Test
    fun `Downloads both files, named by version`() = runTest {
        val update = download(mapOf(APK_LINK to "apk".toResponseBody(), PROFILE_LINK to "profile".toResponseBody()))

        update.apk shouldBe File(directory, "update-r2.apk")
        update.apk.readText() shouldBe "apk"
        update.profile shouldBe File(directory, "update-r2.dm")
        update.profile?.readText() shouldBe "profile"
        progress.shouldBeMonotonicallyIncreasing()
    }

    @Test
    fun `Deletes what earlier downloads left and nothing else`() = runTest {
        listOf("update.apk", "update-r1.apk", "update-r1.dm", "update123.tmp", "crash.txt").forEach {
            File(directory, it).writeText("old")
        }

        val _ = download(mapOf(APK_LINK to "apk".toResponseBody()), profileLink = null)

        fileNames() shouldContainExactlyInAnyOrder listOf("update-r2.apk", "crash.txt")
    }

    @Test
    fun `Without a published profile, downloads the APK alone`() = runTest {
        download(mapOf(APK_LINK to "apk".toResponseBody()), profileLink = null).profile.shouldBeNull()
    }

    @Test
    fun `When the profile fails, keeps the APK alone`() = runTest {
        download(mapOf(APK_LINK to "apk".toResponseBody())).profile.shouldBeNull()
        download(mapOf(APK_LINK to "apk".toResponseBody(), PROFILE_LINK to interruptedBody())).profile.shouldBeNull()

        fileNames() shouldBe listOf("update-r2.apk")
    }

    @Test
    fun `An interrupted APK leaves nothing to install`() = runTest {
        shouldThrow<IOException> {
            download(mapOf(APK_LINK to interruptedBody(), PROFILE_LINK to "profile".toResponseBody()))
        }

        fileNames().shouldBeEmpty()
    }

    @Test
    fun `The APK may take as long as it needs`() = runTest {
        val _ = download(mapOf(APK_LINK to "apk".toResponseBody()), profileLink = null)

        callTimeouts[APK_LINK] shouldBe 0L
    }

    private suspend fun download(
        responses: Map<String, ResponseBody>,
        profileLink: String? = PROFILE_LINK,
    ): AppUpdate {
        val client = OkHttpClient.Builder()
            .callTimeout(2.minutes)
            .addInterceptor { chain ->
                callTimeouts[chain.request().url.toString()] = chain.call().timeout().timeoutNanos()
                val body = responses[chain.request().url.toString()]
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(if (body != null) 200 else 404)
                    .message("")
                    .body(body ?: "".toResponseBody())
                    .build()
            }
            .build()
        val network = mockk<NetworkHelper> { every { this@mockk.client } returns client }
        val context = mockk<Context> { every { externalCacheDir } returns directory }
        return AppUpdateDownloader(context, network).download("r2", APK_LINK, profileLink) { progress += it }
    }

    private fun interruptedBody(): ResponseBody {
        val source = object : ForwardingSource(Buffer().writeUtf8("partial")) {
            override fun read(sink: Buffer, byteCount: Long): Long {
                val bytesRead = super.read(sink, byteCount)
                if (bytesRead == -1L) throw IOException("Connection lost")
                return bytesRead
            }
        }
        return source.buffer().asResponseBody()
    }

    private fun fileNames() = directory.list().orEmpty().toList()

    companion object {
        private const val APK_LINK = "https://example.com/minfus-r2.apk"
        private const val PROFILE_LINK = "https://example.com/minfus-foss-r2.dm"
    }
}
