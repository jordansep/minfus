package eu.kanade.tachiyomi.network

import java.io.IOException

/**
 * Thrown when a site's Cloudflare challenge needs the user, who can complete it in a WebView at [url].
 */
class CloudflareChallengeException(
    val url: String,
    override val message: String,
) : IOException(message)

/**
 * The Cloudflare challenge behind this error, which a call or an extension may have wrapped in another.
 */
val Throwable.cloudflareChallenge: CloudflareChallengeException?
    get() = generateSequence(this) { it.cause }
        .filterIsInstance<CloudflareChallengeException>()
        .firstOrNull()
