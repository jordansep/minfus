package eu.kanade.tachiyomi.network.interceptor

import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes

/**
 * Spaces out the requests to a host for a while after it answers with a Cloudflare challenge, since bursts of them
 * bring on more challenges. Times are readings of a clock that never goes back.
 */
internal class RequestPacer {

    private class Pace(var endsAt: Duration, var nextTurn: Duration)

    private val paces = mutableMapOf<String, Pace>()

    @Synchronized
    fun onChallenge(host: String, now: Duration) {
        val pace = paces.getOrPut(host) { Pace(endsAt = now, nextTurn = now) }
        pace.endsAt = now + PACED_PERIOD
    }

    /**
     * Takes the next turn for a request to [host], and returns how long it has to wait for it.
     */
    @Synchronized
    fun takeTurn(host: String, now: Duration): Duration {
        val pace = paces[host] ?: return Duration.ZERO
        if (now >= pace.endsAt) {
            paces -= host
            return Duration.ZERO
        }
        val turn = maxOf(now, pace.nextTurn)
        pace.nextTurn = turn + TIME_BETWEEN_REQUESTS
        return turn - now
    }

    companion object {
        val PACED_PERIOD = 10.minutes
        val TIME_BETWEEN_REQUESTS = 500.milliseconds
    }
}
