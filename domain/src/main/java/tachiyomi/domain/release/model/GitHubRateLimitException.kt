package tachiyomi.domain.release.model

import kotlin.time.Instant

/**
 * Thrown by an update check when GitHub's API has run out of requests for connections without an account, and
 * checking through GitHub's website failed too. [retryAt] is when the API takes requests again.
 */
class GitHubRateLimitException(val retryAt: Instant) : Exception("GitHub's API limit resets at $retryAt")
