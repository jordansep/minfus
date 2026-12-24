package eu.kanade.tachiyomi.network.interceptor

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class RequestPacerTest {

    private val pacer = RequestPacer()
    private val interval = RequestPacer.TIME_BETWEEN_REQUESTS

    @Test
    fun `a host without challenges never waits`() {
        repeat(3) { pacer.takeTurn("a.com", now = 1.seconds) shouldBe Duration.ZERO }
    }

    @Test
    fun `requests made at once after a challenge take turns`() {
        pacer.onChallenge("a.com", now = 1.seconds)

        List(3) { pacer.takeTurn("a.com", now = 1.seconds) } shouldBe listOf(Duration.ZERO, interval, interval * 2)
    }

    @Test
    fun `a request made after its turn doesn't wait`() {
        pacer.onChallenge("a.com", now = 1.seconds)
        val _ = pacer.takeTurn("a.com", now = 1.seconds)

        pacer.takeTurn("a.com", now = 5.seconds) shouldBe Duration.ZERO
    }

    @Test
    fun `a challenge doesn't slow other hosts`() {
        pacer.onChallenge("a.com", now = 1.seconds)

        repeat(2) { pacer.takeTurn("b.com", now = 1.seconds) shouldBe Duration.ZERO }
    }

    @Test
    fun `a host speeds up again once the period since its last challenge ends`() {
        pacer.onChallenge("a.com", now = Duration.ZERO)
        pacer.onChallenge("a.com", now = 5.minutes)

        List(2) { pacer.takeTurn("a.com", now = 12.minutes) } shouldBe listOf(Duration.ZERO, interval)
        val end = 5.minutes + RequestPacer.PACED_PERIOD
        repeat(2) { pacer.takeTurn("a.com", now = end) shouldBe Duration.ZERO }
    }

    @Test
    fun `a new challenge keeps the turns already taken`() {
        pacer.onChallenge("a.com", now = 1.seconds)
        repeat(2) { val _ = pacer.takeTurn("a.com", now = 1.seconds) }
        pacer.onChallenge("a.com", now = 1.seconds)

        pacer.takeTurn("a.com", now = 1.seconds) shouldBe interval * 2
    }
}
