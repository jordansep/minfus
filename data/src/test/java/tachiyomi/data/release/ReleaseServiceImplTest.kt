package tachiyomi.data.release

import eu.kanade.tachiyomi.network.HttpException
import eu.kanade.tachiyomi.network.NetworkHelper
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.Headers.Companion.toHeaders
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.jupiter.api.Test
import tachiyomi.domain.release.interactor.GetApplicationRelease
import tachiyomi.domain.release.model.GitHubRateLimitException
import java.io.IOException
import kotlin.time.Instant

class ReleaseServiceImplTest {

    private val requestedUrls = mutableListOf<String>()

    private val rateLimitedApi = mapOf(NEWEST_URL to rateLimited(), LATEST_STABLE_URL to rateLimited())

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
        val getApplicationRelease = createGetApplicationRelease(emptyMap(), offlineHosts = setOf(API_HOST, WEB_HOST))

        shouldThrow<IOException> {
            getApplicationRelease.await(arguments(installedCount = 800, includePrerelease = false))
        }
        shouldThrow<IOException> {
            getApplicationRelease.await(arguments(installedCount = 800, includePrerelease = true))
        }
    }

    @Test
    fun `Other HTTP errors still fail`() = runTest {
        val responses = mapOf(LATEST_STABLE_URL to FakeResponse(403, "{}"), NEWEST_URL to FakeResponse(500, "{}"))
        val getApplicationRelease = createGetApplicationRelease(responses)

        shouldThrow<HttpException> {
            getApplicationRelease.await(arguments(installedCount = 800, includePrerelease = false))
        }.code shouldBe 403
        shouldThrow<HttpException> {
            getApplicationRelease.await(arguments(installedCount = 800, includePrerelease = true))
        }.code shouldBe 500
    }

    @Test
    fun `When the API is limited, offers the newest prerelease from the website`() = runTest {
        val responses = rateLimitedApi + mapOf(
            FEED_URL to ok(feed("r815", "r800")),
            releaseJsonUrl("r815") to ok(release("r815", prerelease = true)),
        )

        val result = createGetApplicationRelease(responses)
            .await(arguments(installedCount = 800, includePrerelease = true))

        val release = result.shouldBeInstanceOf<GetApplicationRelease.Result.NewUpdate>().release
        release.version shouldBe "r815"
        release.info shouldBe "Notes"
        release.downloadLink shouldBe "https://example.com/r815.apk"
        requestedUrls shouldBe listOf(NEWEST_URL, FEED_URL, releaseJsonUrl("r815"))
    }

    @Test
    fun `When the API is limited without prereleases, reads the latest stable release from the website`() = runTest {
        val responses = rateLimitedApi + mapOf(
            FEED_URL to ok(feed("r815", "r790")),
            LATEST_STABLE_JSON_URL to ok(release("r790", prerelease = false)),
        )

        val result = createGetApplicationRelease(responses)
            .await(arguments(installedCount = 800, includePrerelease = false))

        result shouldBe GetApplicationRelease.Result.NoNewUpdate
        requestedUrls shouldBe listOf(LATEST_STABLE_URL, LATEST_STABLE_JSON_URL)
    }

    @Test
    fun `When the API is limited and there's no stable release yet, finds no update`() = runTest {
        val responses = rateLimitedApi + mapOf(FEED_URL to ok(feed("r815")))

        val result = createGetApplicationRelease(responses)
            .await(arguments(installedCount = 800, includePrerelease = false))

        result shouldBe GetApplicationRelease.Result.NoNewUpdate
    }

    @Test
    fun `When the API is limited and up to date, finds no update`() = runTest {
        val responses = rateLimitedApi + mapOf(
            FEED_URL to ok(feed("r800", "r790")),
            releaseJsonUrl("r800") to ok(release("r800", prerelease = true)),
            LATEST_STABLE_JSON_URL to ok(release("r800", prerelease = false)),
        )
        val getApplicationRelease = createGetApplicationRelease(responses)

        getApplicationRelease.await(arguments(installedCount = 800, includePrerelease = true)) shouldBe
            GetApplicationRelease.Result.NoNewUpdate
        getApplicationRelease.await(arguments(installedCount = 800, includePrerelease = false)) shouldBe
            GetApplicationRelease.Result.NoNewUpdate
    }

    @Test
    fun `When the API is limited, installs the same APK the API would offer`() = runTest {
        // Once release.json is attached, the API lists it among the assets too
        val apiRelease = release("r815", prerelease = true, extraAssets = listOf(releaseJsonAsset("r815")))
        val websiteRelease = release("r815", prerelease = true)
        val arguments = arguments(installedCount = 800, includePrerelease = true)

        val fromApi = createGetApplicationRelease(mapOf(NEWEST_URL to ok("[$apiRelease]")))
            .await(arguments)
        val fromWebsite = createGetApplicationRelease(
            rateLimitedApi + mapOf(
                FEED_URL to ok(feed("r815")),
                releaseJsonUrl("r815") to ok(websiteRelease),
            ),
        )
            .await(arguments)

        val apiUpdate = fromApi.shouldBeInstanceOf<GetApplicationRelease.Result.NewUpdate>().release
        val websiteUpdate = fromWebsite.shouldBeInstanceOf<GetApplicationRelease.Result.NewUpdate>().release
        websiteUpdate shouldBe apiUpdate
        websiteUpdate.downloadLink shouldBe "https://example.com/r815.apk"
    }

    @Test
    fun `When the API is limited without prereleases, offers a newer stable release from the website`() = runTest {
        val responses = rateLimitedApi + mapOf(LATEST_STABLE_JSON_URL to ok(release("r815", prerelease = false)))

        val result = createGetApplicationRelease(responses)
            .await(arguments(installedCount = 800, includePrerelease = false))

        result.shouldBeInstanceOf<GetApplicationRelease.Result.NewUpdate>().release.version shouldBe "r815"
    }

    @Test
    fun `When the API is limited by a 429, also checks the website`() = runTest {
        val responses = mapOf(
            NEWEST_URL to rateLimited(code = 429),
            FEED_URL to ok(feed("r815")),
            releaseJsonUrl("r815") to ok(release("r815", prerelease = true)),
        )

        val result = createGetApplicationRelease(responses)
            .await(arguments(installedCount = 800, includePrerelease = true))

        result.shouldBeInstanceOf<GetApplicationRelease.Result.NewUpdate>().release.version shouldBe "r815"
    }

    @Test
    fun `When the website fails too, reports the limit and when it resets`() = runTest {
        val failingWebsites = listOf(
            // The feed can't be read
            emptyMap(),
            // The newest release predates release.json
            mapOf(FEED_URL to ok(feed("r815"))),
            mapOf(FEED_URL to FakeResponse(500, "")),
            // The feed lists no release, though the app came from one
            mapOf(FEED_URL to ok(feed())),
        )

        failingWebsites.forEach { website ->
            val error = shouldThrow<GitHubRateLimitException> {
                createGetApplicationRelease(rateLimitedApi + website)
                    .await(arguments(installedCount = 800, includePrerelease = true))
            }

            error.retryAt shouldBe RATE_LIMIT_RESET
            error.suppressed.single().shouldBeInstanceOf<Exception>()
        }

        val stableError = shouldThrow<GitHubRateLimitException> {
            createGetApplicationRelease(rateLimitedApi + mapOf(LATEST_STABLE_JSON_URL to FakeResponse(500, "")))
                .await(arguments(installedCount = 800, includePrerelease = false))
        }
        stableError.retryAt shouldBe RATE_LIMIT_RESET
        stableError.suppressed.single().shouldBeInstanceOf<HttpException>().code shouldBe 500
    }

    @Test
    fun `When the website is unreachable, reports the limit and when it resets`() = runTest {
        val getApplicationRelease = createGetApplicationRelease(rateLimitedApi, offlineHosts = setOf(WEB_HOST))

        listOf(true, false).forEach { includePrerelease ->
            val error = shouldThrow<GitHubRateLimitException> {
                getApplicationRelease.await(arguments(installedCount = 800, includePrerelease = includePrerelease))
            }

            error.retryAt shouldBe RATE_LIMIT_RESET
            error.suppressed.single().shouldBeInstanceOf<IOException>()
        }
    }

    @Test
    fun `A 403 with requests left still fails without checking the website`() = runTest {
        val forbidden = FakeResponse(403, "{}", mapOf(REMAINING_HEADER to "42", RESET_HEADER to RESET_SECONDS))
        val responses = mapOf(
            NEWEST_URL to forbidden,
            LATEST_STABLE_URL to forbidden,
            FEED_URL to ok(feed("r815")),
            releaseJsonUrl("r815") to ok(release("r815", prerelease = true)),
            LATEST_STABLE_JSON_URL to ok(release("r815", prerelease = false)),
        )
        val getApplicationRelease = createGetApplicationRelease(responses)

        listOf(true, false).forEach { includePrerelease ->
            shouldThrow<HttpException> {
                getApplicationRelease.await(arguments(installedCount = 800, includePrerelease = includePrerelease))
            }.code shouldBe 403
        }
        requestedUrls.filter { it.startsWith("https://$WEB_HOST/") }.shouldBeEmpty()
    }

    private fun createGetApplicationRelease(
        responses: Map<String, FakeResponse>,
        offlineHosts: Set<String> = emptySet(),
    ): GetApplicationRelease {
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val url = chain.request().url
                requestedUrls += url.toString()
                if (url.host in offlineHosts) throw IOException("Offline")
                val response = responses[url.toString()] ?: FakeResponse(404, """{"message":"Not Found"}""")
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(response.code)
                    .message("")
                    .headers(response.headers.toHeaders())
                    .body(response.body.toResponseBody("application/json".toMediaType()))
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

    private data class FakeResponse(val code: Int, val body: String, val headers: Map<String, String> = emptyMap())

    private fun ok(body: String) = FakeResponse(200, body)

    private fun rateLimited(code: Int = 403) = FakeResponse(
        code = code,
        body = """{"message":"API rate limit exceeded"}""",
        headers = mapOf(REMAINING_HEADER to "0", RESET_HEADER to RESET_SECONDS),
    )

    private fun release(tag: String, prerelease: Boolean, extraAssets: List<String> = emptyList()): String {
        val apk = """{"name":"minfus-$tag-foss.apk","browser_download_url":"https://example.com/$tag.apk"}"""
        val assets = listOf(apk) + extraAssets
        return """
            {"tag_name":"$tag","body":"Notes","html_url":"https://github.com/$REPOSITORY/releases/tag/$tag",
             "prerelease":$prerelease,
             "assets":[${assets.joinToString(",")}]}
        """.trimIndent()
    }

    private fun releaseJsonAsset(tag: String) =
        """{"name":"release.json","browser_download_url":"${releaseJsonUrl(tag)}"}"""

    private fun feed(vararg tags: String): String {
        val header = """
            <?xml version="1.0" encoding="UTF-8"?>
            <feed xmlns="http://www.w3.org/2005/Atom" xmlns:media="http://search.yahoo.com/mrss/" xml:lang="en-US">
              <id>tag:github.com,2008:https://github.com/$REPOSITORY/releases</id>
              <link type="text/html" rel="alternate" href="https://github.com/$REPOSITORY/releases"/>
              <link type="application/atom+xml" rel="self" href="$FEED_URL"/>
              <title>Release notes from minfus</title>
              <updated>2026-12-19T00:00:00Z</updated>
        """.trimIndent()
        val entries = tags.joinToString("\n") { tag ->
            """
            <entry>
              <id>tag:github.com,2008:Repository/1/$tag</id>
              <updated>2026-12-19T00:00:00Z</updated>
              <link rel="alternate" type="text/html" href="https://github.com/$REPOSITORY/releases/tag/$tag"/>
              <title>Minfus $tag</title>
              <content type="html">&lt;p&gt;Notes&lt;/p&gt;</content>
              <author><name>github-actions[bot]</name></author>
            </entry>
            """.trimIndent()
        }
        return "$header\n$entries\n</feed>"
    }

    private fun releaseJsonUrl(tag: String) = "https://$WEB_HOST/$REPOSITORY/releases/download/$tag/release.json"

    companion object {
        private const val REPOSITORY = "jordansep/minfus"
        private const val API_HOST = "api.github.com"
        private const val WEB_HOST = "github.com"
        private const val NEWEST_URL = "https://$API_HOST/repos/$REPOSITORY/releases?per_page=1"
        private const val LATEST_STABLE_URL = "https://$API_HOST/repos/$REPOSITORY/releases/latest"
        private const val FEED_URL = "https://$WEB_HOST/$REPOSITORY/releases.atom"
        private const val LATEST_STABLE_JSON_URL = "https://$WEB_HOST/$REPOSITORY/releases/latest/download/release.json"

        private const val REMAINING_HEADER = "x-ratelimit-remaining"
        private const val RESET_HEADER = "x-ratelimit-reset"
        private const val RESET_SECONDS = "1797688800"
        private val RATE_LIMIT_RESET = Instant.fromEpochSeconds(RESET_SECONDS.toLong())
    }
}
