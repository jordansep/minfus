package tachiyomi.data.release

import android.os.Build
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.network.GET
import eu.kanade.tachiyomi.network.HttpException
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.network.await
import eu.kanade.tachiyomi.network.awaitSuccess
import eu.kanade.tachiyomi.network.parseAs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.Response
import org.jsoup.Jsoup
import org.jsoup.parser.Parser
import tachiyomi.domain.release.interactor.GetApplicationRelease
import tachiyomi.domain.release.model.GitHubRateLimitException
import tachiyomi.domain.release.model.Release
import tachiyomi.domain.release.service.ReleaseService
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Instant

@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class ReleaseServiceImpl(
    private val networkService: NetworkHelper,
    private val json: Json,
) : ReleaseService {

    override suspend fun latest(arguments: GetApplicationRelease.Arguments): Release? {
        val release = withContext(Dispatchers.IO) {
            try {
                getReleaseFromApi(arguments)
            } catch (e: GitHubRateLimitException) {
                getReleaseFromWebsite(arguments, apiRateLimit = e)
            }
        } ?: return null

        val downloadLink = getDownloadLink(release = release, isFoss = arguments.isFoss) ?: return null

        return Release(
            version = release.version,
            info = release.info.substringBeforeLast("<!-->").replace(gitHubUsernameMentionRegex) { mention ->
                "[${mention.value}](https://github.com/${mention.value.substring(1)})"
            },
            releaseLink = release.releaseLink,
            downloadLink = downloadLink,
        )
    }

    private suspend fun getReleaseFromApi(arguments: GetApplicationRelease.Arguments): GithubRelease? {
        return if (arguments.includePrerelease) {
            getNewestRelease(arguments.repository)
        } else {
            getLatestStableRelease(arguments.repository)
        }
    }

    private suspend fun getNewestRelease(repository: String): GithubRelease? {
        return with(json) {
            networkService.client
                .newCall(GET("https://api.github.com/repos/$repository/releases?per_page=1"))
                .awaitApiSuccess()
                .parseAs<List<GithubRelease>>()
                .firstOrNull()
        }
    }

    private suspend fun getLatestStableRelease(repository: String): GithubRelease? {
        return try {
            with(json) {
                networkService.client
                    .newCall(GET("https://api.github.com/repos/$repository/releases/latest"))
                    .awaitApiSuccess()
                    .parseAs<GithubRelease>()
            }
        } catch (e: HttpException) {
            // GitHub answers 404 while every release is still a prerelease
            if (e.code == 404) null else throw e
        }
    }

    /**
     * Like [awaitSuccess], but throws [GitHubRateLimitException] once the API has no requests left for this
     * connection.
     */
    private suspend fun Call.awaitApiSuccess(): Response {
        val response = await()
        if (response.isSuccessful) return response

        response.close()
        val isRateLimited = response.code in RATE_LIMIT_CODES && response.header("x-ratelimit-remaining") == "0"
        val resetEpochSeconds = response.header("x-ratelimit-reset")?.toLongOrNull()
        if (isRateLimited && resetEpochSeconds != null) {
            throw GitHubRateLimitException(retryAt = Instant.fromEpochSeconds(resetEpochSeconds))
        }
        throw HttpException(response.code)
    }

    /**
     * Reads the release.json the release workflow attaches to every release, a copy of the API's answer for it,
     * because requests to the website don't count towards the API's limit.
     */
    private suspend fun getReleaseFromWebsite(
        arguments: GetApplicationRelease.Arguments,
        apiRateLimit: GitHubRateLimitException,
    ): GithubRelease? {
        return try {
            if (arguments.includePrerelease) {
                getNewestReleaseFromWebsite(arguments.repository)
            } else {
                getLatestStableReleaseFromWebsite(arguments.repository)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            apiRateLimit.addSuppressed(e)
            throw apiRateLimit
        }
    }

    private suspend fun getNewestReleaseFromWebsite(repository: String): GithubRelease {
        val feed = networkService.client
            .newCall(GET("https://github.com/$repository/releases.atom"))
            .awaitSuccess()
            .body
            .string()
        // The app was installed from a release, so a feed without one means the website failed
        val newestTag = Jsoup.parse(feed, "", Parser.xmlParser())
            .selectFirst("entry > link")
            ?.attr("href")
            ?.substringAfterLast('/')
            ?: error("GitHub's release feed lists no release")

        return with(json) {
            networkService.client
                .newCall(GET("https://github.com/$repository/releases/download/$newestTag/release.json"))
                .awaitSuccess()
                .parseAs<GithubRelease>()
        }
    }

    private suspend fun getLatestStableReleaseFromWebsite(repository: String): GithubRelease? {
        return try {
            with(json) {
                networkService.client
                    .newCall(GET("https://github.com/$repository/releases/latest/download/release.json"))
                    .awaitSuccess()
                    .parseAs<GithubRelease>()
            }
        } catch (e: HttpException) {
            // GitHub answers 404 while every release is still a prerelease
            if (e.code == 404) null else throw e
        }
    }

    private fun getDownloadLink(release: GithubRelease, isFoss: Boolean): String? {
        // Other assets, like release.json, name no ABI either and would take the universal APK's place
        val apks = release.assets.filter { it.name.endsWith(".apk") }
        val map = apks.associate { asset ->
            BUILD_TYPES.find { "-$it" in asset.name } to asset.downloadLink
        }

        return if (!isFoss) {
            map[Build.SUPPORTED_ABIS[0]] ?: map[null]
        } else {
            map[FOSS]
        }
    }

    companion object {
        private const val FOSS = "foss"
        private val BUILD_TYPES = listOf(FOSS, "arm64-v8a", "armeabi-v7a", "x86_64", "x86")

        // GitHub answers either one once the API has no requests left
        private val RATE_LIMIT_CODES = setOf(403, 429)

        /**
         * Regular expression that matches a mention to a valid GitHub username, like it's
         * done in GitHub Flavored Markdown. It follows these constraints:
         *
         * - Alphanumeric with single hyphens (no consecutive hyphens)
         * - Cannot begin or end with a hyphen
         * - Max length of 39 characters
         *
         * Reference: https://stackoverflow.com/a/30281147
         */
        private val gitHubUsernameMentionRegex = """\B@([a-z0-9](?:-(?=[a-z0-9])|[a-z0-9]){0,38}(?<=[a-z0-9]))"""
            .toRegex(RegexOption.IGNORE_CASE)
    }
}
