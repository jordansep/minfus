package eu.kanade.tachiyomi.network.interceptor

import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes

/**
 * Spaces out the requests to a host for a while after it answers with a Cloudflare challenge, since bursts of them
 * bring on more challenges. Times are readings of a clock that never goes back.
 */
internal class RequestPacer {

    private class Pace(var endsAt: Duration, var nextTurn: Duration) {
        val waiting = mutableListOf<Any>()
    }

    private val paces = mutableMapOf<String, Pace>()

    @Synchronized
    fun onChallenge(host: String, now: Duration) {
        val pace = paces.getOrPut(host) { Pace(endsAt = now, nextTurn = now) }
        pace.endsAt = now + PACED_PERIOD
    }

    /**
     * Blocks until a request to [host] may go, in the order they arrived. A canceled one returns false and takes no
     * turn, so it doesn't hold back the ones behind it.
     */
    fun awaitTurn(host: String, isCanceled: () -> Boolean, now: () -> Duration, sleep: (Duration) -> Unit): Boolean {
        val request = Any()
        if (!join(host, request, now())) return !isCanceled()
        try {
            while (!isCanceled()) {
                val wait = takeTurn(host, request, now())
                if (wait <= Duration.ZERO) return true
                // In short steps, to notice a cancellation or that the requests ahead left
                sleep(minOf(wait, TIME_BETWEEN_REQUESTS))
            }
            return false
        } finally {
            leave(host, request)
        }
    }

    /** Puts [request] in the queue of [host], unless it isn't paced. */
    @Synchronized
    private fun join(host: String, request: Any, now: Duration): Boolean {
        val pace = paces[host] ?: return false
        if (now >= pace.endsAt) {
            if (pace.waiting.isEmpty()) paces -= host
            return false
        }
        pace.waiting += request
        return true
    }

    /** Takes the turn of [request] if it has come, or returns how long is left for it. */
    @Synchronized
    private fun takeTurn(host: String, request: Any, now: Duration): Duration {
        val pace = paces.getValue(host)
        val requestsAhead = pace.waiting.indexOf(request)
        val turn = maxOf(now, pace.nextTurn) + TIME_BETWEEN_REQUESTS * requestsAhead
        if (turn > now) return turn - now

        pace.nextTurn = now + TIME_BETWEEN_REQUESTS
        pace.waiting -= request
        return Duration.ZERO
    }

    @Synchronized
    private fun leave(host: String, request: Any) {
        paces[host]?.waiting?.remove(request)
    }

    companion object {
        val PACED_PERIOD = 10.minutes
        val TIME_BETWEEN_REQUESTS = 500.milliseconds
    }
}
