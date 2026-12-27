package minfus.covers

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * Times the covers each source downloads, to know when there's room to download more before they're seen.
 *
 * The time a cover takes is used instead of the speed Android reports for the Wi-Fi, which is the one up to the router
 * and says nothing about the internet connection, the source or the size of its covers.
 */
@SingleIn(AppScope::class)
class CoverDownloads(private val timeSource: TimeSource) {

    @Inject
    constructor() : this(TimeSource.Monotonic)

    private data class Downloads(val visible: Int = 0, val lastTimes: List<Duration> = emptyList()) {

        val areTimed: Boolean
            get() = lastTimes.size == COVERS_TIMED

        val areSlow: Boolean
            get() = areTimed && lastTimes.reduce(Duration::plus) / COVERS_TIMED > SMOOTH_TIME

        val haveRoom: Boolean
            get() = visible == 0 && areTimed && !areSlow
    }

    private val downloadsBySource = ConcurrentHashMap<Long, MutableStateFlow<Downloads>>()

    private fun downloadsOf(sourceId: Long) = downloadsBySource.computeIfAbsent(sourceId) {
        MutableStateFlow(Downloads())
    }

    /** Whether the last covers of the source came fast enough and none on screen is still downloading. */
    fun hasRoom(sourceId: Long): Boolean = downloadsOf(sourceId).value.haveRoom

    fun hasRoomAsFlow(sourceId: Long): Flow<Boolean> {
        return downloadsOf(sourceId).map { it.haveRoom }.distinctUntilChanged()
    }

    /**
     * Waits until none on screen is downloading, and for as long as the last covers came slowly. Unlike [hasRoom], a
     * source with no covers timed yet has room, as its popular ones may all come from the disk.
     */
    suspend fun awaitRoom(sourceId: Long) {
        val _ = downloadsOf(sourceId).first { it.visible == 0 && !it.areSlow }
    }

    suspend fun <T> time(sourceId: Long, isAhead: Boolean, download: suspend () -> T): T {
        val downloads = downloadsOf(sourceId)
        val visible = if (isAhead) 0 else 1
        downloads.update { it.copy(visible = it.visible + visible) }
        val start = timeSource.markNow()
        var hasSucceeded = false
        try {
            return download().also { hasSucceeded = true }
        } finally {
            val time = start.elapsedNow()
            // One that fails or is scrolled past early says nothing, but one that was already late does
            val isTelling = hasSucceeded || time > SMOOTH_TIME
            downloads.update {
                it.copy(
                    visible = it.visible - visible,
                    lastTimes = if (isTelling) (it.lastTimes + time).takeLast(COVERS_TIMED) else it.lastTimes,
                )
            }
        }
    }

    companion object {
        const val COVERS_TIMED = 6
        val SMOOTH_TIME = 1.seconds
    }
}
