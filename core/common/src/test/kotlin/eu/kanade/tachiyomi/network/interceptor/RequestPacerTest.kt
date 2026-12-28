package eu.kanade.tachiyomi.network.interceptor

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class RequestPacerTest {

    private val pacer = RequestPacer()
    private val interval = RequestPacer.TIME_BETWEEN_REQUESTS

    private var time = Duration.ZERO

    /** Waits for a turn on a clock only this request's sleeps move, and returns whether it may go. */
    private fun awaitTurn(host: String = "a.com", isCanceled: () -> Boolean = { false }): Boolean {
        return pacer.awaitTurn(host, isCanceled, now = { time }, sleep = { time += it })
    }

    private fun waitFor(host: String = "a.com"): Duration {
        val start = time
        awaitTurn(host) shouldBe true
        return time - start
    }

    @Test
    fun `a host without challenges never waits`() {
        repeat(3) { waitFor() shouldBe Duration.ZERO }
    }

    @Test
    fun `requests after a challenge take turns`() {
        pacer.onChallenge("a.com", now = time)

        List(3) { waitFor() } shouldBe listOf(Duration.ZERO, interval, interval)
    }

    @Test
    fun `a request made after its turn doesn't wait`() {
        pacer.onChallenge("a.com", now = time)
        val _ = waitFor()
        time = 5.seconds

        waitFor() shouldBe Duration.ZERO
    }

    @Test
    fun `a challenge doesn't slow other hosts`() {
        pacer.onChallenge("a.com", now = time)

        repeat(2) { waitFor("b.com") shouldBe Duration.ZERO }
    }

    @Test
    fun `a host speeds up again once the period since its last challenge ends`() {
        pacer.onChallenge("a.com", now = Duration.ZERO)
        pacer.onChallenge("a.com", now = 5.minutes)
        time = 12.minutes

        List(2) { waitFor() } shouldBe listOf(Duration.ZERO, interval)
        time = 5.minutes + RequestPacer.PACED_PERIOD
        repeat(2) { waitFor() shouldBe Duration.ZERO }
    }

    @Test
    fun `a canceled request doesn't take a turn`() {
        pacer.onChallenge("a.com", now = time)
        val _ = awaitTurn()

        awaitTurn(isCanceled = { true }) shouldBe false
        val _ = awaitTurn()

        time shouldBe interval
    }

    @Test
    fun `a request canceled while waiting leaves its turn to the next one`() {
        pacer.onChallenge("a.com", now = time)
        val _ = awaitTurn()

        awaitTurn(isCanceled = { time > Duration.ZERO }) shouldBe false
        val _ = awaitTurn()

        time shouldBe interval
    }

    @Test
    fun `a later request doesn't go before one already waiting`() {
        pacer.onChallenge("a.com", now = time)
        val _ = waitFor()
        var laterWent: Boolean? = null

        val _ = pacer.awaitTurn("a.com", isCanceled = { false }, now = { time }) { slept ->
            time += slept
            if (laterWent == null) {
                var hasSlept = false
                laterWent = pacer.awaitTurn("a.com", { hasSlept }, now = { time }, sleep = { hasSlept = true })
            }
        }

        laterWent shouldBe false
    }

    @Test
    fun `a new challenge keeps the turns already taken`() {
        pacer.onChallenge("a.com", now = time)
        val _ = waitFor()
        pacer.onChallenge("a.com", now = time)

        waitFor() shouldBe interval
    }
}
