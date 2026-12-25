package tachiyomi.data.release

import android.os.Build
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.network.GET
import eu.kanade.tachiyomi.network.HttpException
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.network.awaitSuccess
import eu.kanade.tachiyomi.network.parseAs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import tachiyomi.domain.release.interactor.GetApplicationRelease
import tachiyomi.domain.release.model.Release
import tachiyomi.domain.release.service.ReleaseService

@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class ReleaseServiceImpl(
    private val networkService: NetworkHelper,
    private val json: Json,
) : ReleaseService {

    override suspend fun latest(arguments: GetApplicationRelease.Arguments): Release? {
        val release = withContext(Dispatchers.IO) {
            if (arguments.includePrerelease) {
                getNewestRelease(arguments.repository)
            } else {
                getLatestStableRelease(arguments.repository)
            }
        } ?: return null

        val downloadLink = if (arguments.isFoss) {
            getApkLinks(release.assets)[FOSS]
        } else {
            getApkLink(release.assets, abi = Build.SUPPORTED_ABIS[0])
        }
        if (downloadLink == null) return null

        return Release(
            version = release.version,
            info = release.info.substringBeforeLast("<!-->").replace(gitHubUsernameMentionRegex) { mention ->
                "[${mention.value}](https://github.com/${mention.value.substring(1)})"
            },
            releaseLink = release.releaseLink,
            downloadLink = downloadLink,
            profileLink = release.assets.find { it.name.endsWith(".dm") }?.downloadLink,
        )
    }

    private suspend fun getNewestRelease(repository: String): GithubRelease? {
        return with(json) {
            networkService.client
                .newCall(GET("https://api.github.com/repos/$repository/releases?per_page=1"))
                .awaitSuccess()
                .parseAs<List<GithubRelease>>()
                .firstOrNull()
        }
    }

    private suspend fun getLatestStableRelease(repository: String): GithubRelease? {
        return try {
            with(json) {
                networkService.client
                    .newCall(GET("https://api.github.com/repos/$repository/releases/latest"))
                    .awaitSuccess()
                    .parseAs<GithubRelease>()
            }
        } catch (e: HttpException) {
            // GitHub answers 404 while every release is still a prerelease
            if (e.code == 404) null else throw e
        }
    }

    internal fun getApkLink(assets: List<GitHubAsset>, abi: String): String? {
        val apkLinks = getApkLinks(assets)
        return apkLinks[abi] ?: apkLinks[null]
    }

    private fun getApkLinks(assets: List<GitHubAsset>): Map<String?, String> {
        return assets
            .filter { it.name.endsWith(".apk") }
            .associate { asset -> BUILD_TYPES.find { "-$it" in asset.name } to asset.downloadLink }
    }

    companion object {
        private const val FOSS = "foss"
        private val BUILD_TYPES = listOf(FOSS, "arm64-v8a", "armeabi-v7a", "x86_64", "x86")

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
