package minfus.covers

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource
import org.junit.jupiter.api.Test
import java.io.IOException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class CoverDownloadsTest {

    @Test
    fun `there's no room until enough covers are timed`() = runTest {
        val downloads = CoverDownloads(testTimeSource)

        downloads.downloadCovers(CoverDownloads.COVERS_TIMED - 1, 200.milliseconds)
        downloads.hasRoom(SOURCE) shouldBe false

        downloads.downloadCovers(1, 200.milliseconds)
        downloads.hasRoom(SOURCE) shouldBe true
    }

    @Test
    fun `there's no room when covers are slow, until they're fast again`() = runTest {
        val downloads = CoverDownloads(testTimeSource)

        downloads.downloadCovers(CoverDownloads.COVERS_TIMED, 3.seconds)
        downloads.hasRoom(SOURCE) shouldBe false

        downloads.downloadCovers(CoverDownloads.COVERS_TIMED, 200.milliseconds)
        downloads.hasRoom(SOURCE) shouldBe true
    }

    @Test
    fun `slow covers downloaded ahead take the room away`() = runTest {
        val downloads = CoverDownloads(testTimeSource)
        downloads.downloadCovers(CoverDownloads.COVERS_TIMED, 200.milliseconds)

        downloads.time(SOURCE, isAhead = true) { delay(10.seconds) }

        downloads.hasRoom(SOURCE) shouldBe false
    }

    @Test
    fun `covers on screen take the room only while they download`() = runTest {
        val downloads = CoverDownloads(testTimeSource)
        downloads.downloadCovers(CoverDownloads.COVERS_TIMED, 200.milliseconds)
        val hadRoom = mutableListOf<Boolean>()
        backgroundScope.launch { downloads.hasRoomAsFlow(SOURCE).toList(hadRoom) }
        runCurrent()

        val job = launch { downloads.time(SOURCE, isAhead = false) { delay(300.milliseconds) } }
        runCurrent()
        job.join()
        runCurrent()

        hadRoom shouldContainExactly listOf(true, false, true)
    }

    @Test
    fun `a cover scrolled past counts only when it was already late`() = runTest {
        val downloads = CoverDownloads(testTimeSource)
        downloads.downloadCovers(CoverDownloads.COVERS_TIMED, 200.milliseconds)

        downloads.cancelCoverAfter(500.milliseconds)
        downloads.hasRoom(SOURCE) shouldBe true

        downloads.cancelCoverAfter(8.seconds)
        downloads.hasRoom(SOURCE) shouldBe false
    }

    @Test
    fun `covers that fail right away don't count as fast ones`() = runTest {
        val downloads = CoverDownloads(testTimeSource)

        repeat(CoverDownloads.COVERS_TIMED) {
            shouldThrow<IOException> { downloads.time(SOURCE, isAhead = false) { throw IOException() } }
        }

        downloads.hasRoom(SOURCE) shouldBe false
    }

    @Test
    fun `a fast source doesn't make room in another`() = runTest {
        val downloads = CoverDownloads(testTimeSource)

        downloads.downloadCovers(CoverDownloads.COVERS_TIMED, 200.milliseconds)

        downloads.hasRoom(SOURCE + 1) shouldBe false
    }

    @Test
    fun `waiting for room lasts while covers are on screen or slow, not until some are timed`() = runTest {
        val downloads = CoverDownloads(testTimeSource)
        downloads.awaitRoom(SOURCE)

        val onScreen = launch { downloads.time(SOURCE, isAhead = false) { delay(300.milliseconds) } }
        runCurrent()
        downloads.awaitRoom(SOURCE)
        onScreen.isCompleted shouldBe true

        downloads.downloadCovers(CoverDownloads.COVERS_TIMED, 3.seconds)
        val waiting = launch { downloads.awaitRoom(SOURCE) }
        runCurrent()
        waiting.isCompleted shouldBe false

        downloads.downloadCovers(CoverDownloads.COVERS_TIMED, 200.milliseconds)
        runCurrent()
        waiting.isCompleted shouldBe true
    }

    private suspend fun CoverDownloads.downloadCovers(count: Int, time: Duration) {
        repeat(count) { time(SOURCE, isAhead = false) { delay(time) } }
    }

    private suspend fun CoverDownloads.cancelCoverAfter(time: Duration) = coroutineScope {
        val job = launch { time(SOURCE, isAhead = false) { delay(Duration.INFINITE) } }
        delay(time)
        job.cancelAndJoin()
    }
}

private const val SOURCE = 1L
