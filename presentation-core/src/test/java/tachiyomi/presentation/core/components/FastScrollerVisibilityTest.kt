package tachiyomi.presentation.core.components

import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Delay
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.InternalCoroutinesApi
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import kotlin.coroutines.CoroutineContext
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes

@OptIn(ExperimentalCoroutinesApi::class)
class FastScrollerVisibilityTest {

    private val scrolled = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private val isDragged = MutableStateFlow(false)
    private var isAllowed = true
    private var isVisible = false

    @Test
    fun `Starts no timers while the list is still`() = runTest {
        val dispatcher = TimerCountingDispatcher(StandardTestDispatcher(testScheduler))
        startUpdating(dispatcher)

        advanceTimeBy(5.minutes)
        dispatcher.timersStarted shouldBe 0

        scrolled.emit(Unit)
        advanceTimeBy(1.minutes)
        val timersAfterScrolling = dispatcher.timersStarted
        advanceTimeBy(5.minutes)
        dispatcher.timersStarted shouldBe timersAfterScrolling
    }

    @Test
    fun `Shows on scroll and hides after a while`() = runTest {
        startUpdating()

        scrolled.emit(Unit)
        runCurrent()
        isVisible shouldBe true

        advanceTimeBy(ScrollBarVisibilityDuration)
        isVisible shouldBe true
        runCurrent()
        isVisible shouldBe false
    }

    @Test
    fun `Stays while scrolling goes on`() = runTest {
        startUpdating()

        repeat(300) {
            scrolled.emit(Unit)
            advanceTimeBy(16.milliseconds)
            isVisible shouldBe true
        }

        advanceTimeBy(ScrollBarVisibilityDuration - 16.milliseconds)
        isVisible shouldBe true
        advanceTimeBy(200.milliseconds)
        isVisible shouldBe false
    }

    @Test
    fun `Stays while held still and hides after letting go`() = runTest {
        startUpdating()

        scrolled.emit(Unit)
        advanceTimeBy(1000.milliseconds)
        isDragged.value = true
        advanceTimeBy(1.minutes)
        isVisible shouldBe true

        isDragged.value = false
        advanceTimeBy(ScrollBarVisibilityDuration)
        isVisible shouldBe true
        runCurrent()
        isVisible shouldBe false
    }

    @Test
    fun `Hides right away when it stops being allowed`() = runTest {
        startUpdating()

        scrolled.emit(Unit)
        advanceTimeBy(1000.milliseconds)
        isVisible shouldBe true

        isAllowed = false
        scrolled.emit(Unit)
        runCurrent()
        isVisible shouldBe false
    }

    private fun TestScope.startUpdating(
        dispatcher: CoroutineDispatcher = StandardTestDispatcher(testScheduler),
    ) {
        backgroundScope.launch(dispatcher) {
            updateThumbVisibility(
                scrolled = scrolled,
                isDragged = isDragged,
                thumbAllowed = { isAllowed },
                show = { isVisible = true },
                hide = { isVisible = false },
            )
        }
        runCurrent()
    }
}

@OptIn(InternalCoroutinesApi::class)
private class TimerCountingDispatcher(
    private val dispatcher: TestDispatcher,
) : CoroutineDispatcher(), Delay by dispatcher {
    var timersStarted = 0
        private set

    override fun dispatch(context: CoroutineContext, block: Runnable) = dispatcher.dispatch(context, block)

    override fun scheduleResumeAfterDelay(timeMillis: Long, continuation: CancellableContinuation<Unit>) {
        timersStarted++
        dispatcher.scheduleResumeAfterDelay(timeMillis, continuation)
    }
}
