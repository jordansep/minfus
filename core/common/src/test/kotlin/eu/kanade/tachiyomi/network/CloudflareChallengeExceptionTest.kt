package eu.kanade.tachiyomi.network

import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import java.io.IOException

class CloudflareChallengeExceptionTest {

    private val challenge = CloudflareChallengeException(url = "https://source.com", message = "Verify")

    @Test
    fun `a challenge is its own`() {
        challenge.cloudflareChallenge shouldBe challenge
    }

    @Test
    fun `a challenge is found under what wraps it`() {
        // Call.await does this to every error of a request
        val wrapped = IOException(challenge.message, challenge)

        wrapped.cloudflareChallenge shouldBe challenge
        RuntimeException(wrapped).cloudflareChallenge shouldBe challenge
    }

    @Test
    fun `another error has no challenge`() {
        IOException("timeout", IllegalStateException()).cloudflareChallenge.shouldBeNull()
    }
}
