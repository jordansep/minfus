package tachiyomi.presentation.core.components

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.transform
import kotlin.time.Duration.Companion.seconds

internal val ScrollBarVisibilityDuration = 2.seconds
private val ScrollThrottle = 0.1.seconds

/** Shows the thumb while the list scrolls or the thumb is held, and hides it some time after. */
internal suspend fun updateThumbVisibility(
    scrolled: Flow<Unit>,
    isDragged: Flow<Boolean>,
    thumbAllowed: () -> Boolean,
    show: suspend () -> Unit,
    hide: suspend () -> Unit,
) {
    // Not sample(), whose timer never stops, even with the list still or the app in the background
    val throttledScrolls = scrolled.transform {
        emit(it)
        delay(ScrollThrottle)
    }
    combine(throttledScrolls, isDragged) { _, dragged -> dragged }
        .collectLatest { dragged ->
            if (thumbAllowed()) {
                show()
                if (dragged) return@collectLatest
                delay(ScrollBarVisibilityDuration)
            }
            hide()
        }
}
