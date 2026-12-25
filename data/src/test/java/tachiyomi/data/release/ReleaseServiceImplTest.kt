package tachiyomi.data.release

import eu.kanade.tachiyomi.network.HttpException
import eu.kanade.tachiyomi.network.NetworkHelper
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.jupiter.api.Test
import tachiyomi.domain.release.interactor.GetApplicationRelease
import java.io.IOException

class ReleaseServiceImplTest {

    private val requestedUrls = mutableListOf<String>()

    @Test
    fun `With prereleases included, offers a newer prerelease`() = runTest {
        val result = createGetApplicationRelease(mapOf(NEWEST_URL to ok("[${release("r815", prerelease = true)}]")))
            .await(arguments(installedCount = 800, includePrerelease = true))

        result.shouldBeInstanceOf<GetApplicationRelease.Result.NewUpdate>().release.version shouldBe "r815"
        requestedUrls shouldBe listOf(NEWEST_URL)
    }

    @Test
    fun `Without prereleases, ignores a newer prerelease`() = runTest {
        val responses = mapOf(
            NEWEST_URL to ok("[${release("r815", prerelease = true)}]"),
            LATEST_STABLE_URL to ok(release("r790", prerelease = false)),
        )

        val result = createGetApplicationRelease(responses)
            .await(arguments(installedCount = 800, includePrerelease = false))

        result shouldBe GetApplicationRelease.Result.NoNewUpdate
        requestedUrls shouldBe listOf(LATEST_STABLE_URL)
    }

    @Test
    fun `Without prereleases and no stable release yet, finds no update`() = runTest {
        val responses = mapOf(NEWEST_URL to ok("[${release("r815", prerelease = true)}]"))

        val result = createGetApplicationRelease(responses)
            .await(arguments(installedCount = 800, includePrerelease = false))

        result shouldBe GetApplicationRelease.Result.NoNewUpdate
    }

    @Test
    fun `Without prereleases, offers a promoted stable release`() = runTest {
        val responses = mapOf(LATEST_STABLE_URL to ok(release("r815", prerelease = false)))

        val result = createGetApplicationRelease(responses)
            .await(arguments(installedCount = 800, includePrerelease = false))

        result.shouldBeInstanceOf<GetApplicationRelease.Result.NewUpdate>().release.version shouldBe "r815"
    }

    @Test
    fun `When up to date, finds no update`() = runTest {
        val responses = mapOf(
            NEWEST_URL to ok("[${release("r815", prerelease = true)}]"),
            LATEST_STABLE_URL to ok(release("r815", prerelease = false)),
        )
        val getApplicationRelease = createGetApplicationRelease(responses)

        getApplicationRelease.await(arguments(installedCount = 815, includePrerelease = true)) shouldBe
            GetApplicationRelease.Result.NoNewUpdate
        getApplicationRelease.await(arguments(installedCount = 815, includePrerelease = false)) shouldBe
            GetApplicationRelease.Result.NoNewUpdate
    }

    @Test
    fun `With no releases at all, finds no update`() = runTest {
        createGetApplicationRelease(mapOf(NEWEST_URL to ok("[]")))
            .await(arguments(installedCount = 800, includePrerelease = true)) shouldBe
            GetApplicationRelease.Result.NoNewUpdate
    }

    @Test
    fun `When offline, still fails`() = runTest {
        val getApplicationRelease = createGetApplicationRelease(emptyMap(), offline = true)

        shouldThrow<IOException> {
            getApplicationRelease.await(arguments(installedCount = 800, includePrerelease = false))
        }
        shouldThrow<IOException> {
            getApplicationRelease.await(arguments(installedCount = 800, includePrerelease = true))
        }
    }

    @Test
    fun `Other HTTP errors still fail`() = runTest {
        val responses = mapOf(LATEST_STABLE_URL to (403 to "{}"), NEWEST_URL to (500 to "{}"))
        val getApplicationRelease = createGetApplicationRelease(responses)

        shouldThrow<HttpException> {
            getApplicationRelease.await(arguments(installedCount = 800, includePrerelease = false))
        }.code shouldBe 403
        shouldThrow<HttpException> {
            getApplicationRelease.await(arguments(installedCount = 800, includePrerelease = true))
        }.code shouldBe 500
    }

    @Test
    fun `Every ABI gets its own APK, whatever the order of the files`() {
        val service = ReleaseServiceImpl(mockk(), mockk())

        listOf(PUBLISHED_ASSETS, PUBLISHED_ASSETS.reversed()).forEach { assets ->
            EXPECTED_APKS.forEach { (abi, apk) ->
                service.getApkLink(assets, abi) shouldBe apk
            }
        }
    }

    @Test
    fun `Versions already installed still get their APK, whatever the order of the files`() {
        listOf(PUBLISHED_ASSETS, PUBLISHED_ASSETS.reversed()).forEach { assets ->
            EXPECTED_APKS.forEach { (abi, apk) ->
                getDownloadLinkInR8442(assets, abi) shouldBe apk
            }
        }
    }

    @Test
    fun `A profile is offered only when it's published`() = runTest {
        val apk = """{"name":"minfus-foss-r815.apk","browser_download_url":"apk"}"""
        val profile = """{"name":"minfus-foss-r815.dm","browser_download_url":"dm"}"""

        profileLinkWith(assets = "$apk,$profile") shouldBe "dm"
        profileLinkWith(assets = apk) shouldBe null
    }

    private suspend fun profileLinkWith(assets: String): String? {
        val release = """{"tag_name":"r815","body":"Notes","html_url":"release","assets":[$assets]}"""
        val result = createGetApplicationRelease(mapOf(LATEST_STABLE_URL to ok(release)))
            .await(arguments(installedCount = 800, includePrerelease = false))
        return result.shouldBeInstanceOf<GetApplicationRelease.Result.NewUpdate>().release.profileLink
    }

    // The rule of r8442, copied as it was released. It has to stay as is, since the versions using it can't change
    private fun getDownloadLinkInR8442(assets: List<GitHubAsset>, abi: String): String? {
        val buildTypes = listOf("foss", "arm64-v8a", "armeabi-v7a", "x86_64", "x86")
        val map = assets.associate { asset ->
            buildTypes.find { "-$it" in asset.name } to asset.downloadLink
        }
        return map[abi] ?: map[null]
    }

    private fun createGetApplicationRelease(
        responses: Map<String, Pair<Int, String>>,
        offline: Boolean = false,
    ): GetApplicationRelease {
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val url = chain.request().url.toString()
                requestedUrls += url
                if (offline) throw IOException("Offline")
                val (code, body) = responses[url] ?: (404 to """{"message":"Not Found"}""")
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(code)
                    .message("")
                    .body(body.toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()
        val networkHelper = mockk<NetworkHelper> { every { this@mockk.client } returns client }
        val json = Json { ignoreUnknownKeys = true }
        return GetApplicationRelease(ReleaseServiceImpl(networkHelper, json))
    }

    // FOSS, because the ABI lookup for other builds reads Build.SUPPORTED_ABIS, which is null in unit tests
    private fun arguments(installedCount: Int, includePrerelease: Boolean) = GetApplicationRelease.Arguments(
        isFoss = true,
        isNightly = true,
        commitCount = installedCount,
        versionName = "0.21.3",
        repository = REPOSITORY,
        includePrerelease = includePrerelease,
    )

    private fun ok(body: String) = 200 to body

    private fun release(tag: String, prerelease: Boolean) = """
        {"tag_name":"$tag","body":"Notes","html_url":"https://github.com/$REPOSITORY/releases/tag/$tag",
         "prerelease":$prerelease,
         "assets":[{"name":"minfus-$tag-foss.apk","browser_download_url":"https://example.com/$tag.apk"}]}
    """.trimIndent()

    companion object {
        private const val REPOSITORY = "jordansep/minfus"
        private const val NEWEST_URL = "https://api.github.com/repos/$REPOSITORY/releases?per_page=1"
        private const val LATEST_STABLE_URL = "https://api.github.com/repos/$REPOSITORY/releases/latest"

        // Named as minfus-release.yml publishes them
        private val PUBLISHED_ASSETS = listOf("minfus-r8500.apk", "minfus-arm64-v8a-r8500.apk", "minfus-foss-r8500.dm")
            .map { GitHubAsset(name = it, downloadLink = it) }
        private val EXPECTED_APKS = mapOf(
            "arm64-v8a" to "minfus-arm64-v8a-r8500.apk",
            "armeabi-v7a" to "minfus-r8500.apk",
            "x86" to "minfus-r8500.apk",
            "x86_64" to "minfus-r8500.apk",
        )
    }
}
