package minfus.linked

import android.content.Context
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.domain.track.service.TrackPreferences
import eu.kanade.tachiyomi.data.track.TrackerManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import logcat.LogPriority
import mihon.core.metro.AppCoroutineScope
import tachiyomi.core.common.util.system.logcat
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

/** Your whole list on one tracker, as the [account] had it the last time all of it arrived. */
@Serializable
data class TrackerList(val account: String, val works: List<ListedWork>)

/**
 * Keeps your AniList and MyAnimeList lists on the phone. They're requested when the app starts and when you log in,
 * never while browsing.
 */
@Inject
@SingleIn(AppScope::class)
class TrackerListStore(
    context: Context,
    @AppCoroutineScope private val scope: CoroutineScope,
    private val trackerManager: TrackerManager,
    private val trackPreferences: TrackPreferences,
    json: Json,
) {

    private val file = JsonFile(
        file = File(context.filesDir, "minfus/tracker_lists.json"),
        serializer = MapSerializer(Long.serializer(), TrackerList.serializer()),
        json = json,
    )

    /** The saved lists by tracker id. */
    private val lists = MutableStateFlow<Map<Long, TrackerList>>(emptyMap())

    private val isStarted = AtomicBoolean(false)

    // Both trackers save to the same file
    private val saveMutex = Mutex()

    /** The works in your lists, those in both of them joined. */
    val followedWorks: Flow<List<FollowedWork>> = lists
        .map { savedLists -> joinLists(savedLists.values.flatMap { it.works }) }

    /** Reads the saved lists and requests them again. Only the first call does anything, however often it's called. */
    fun start() {
        if (!isStarted.compareAndSet(false, true)) return

        scope.launch(Dispatchers.IO) {
            file.read()?.let { lists.value = it }
            listOf<ListTracker>(trackerManager.aniList, trackerManager.myAnimeList).forEach { tracker ->
                launch { sessions(tracker).collectLatest { session -> if (session != null) refresh(tracker, session) } }
            }
        }
    }

    /** The current login, or null while logged out. Logging in again gives a new one, even to the same account. */
    private fun sessions(tracker: ListTracker): Flow<Session?> {
        return combine(
            trackPreferences.trackUsername(tracker).changes(),
            trackPreferences.trackPassword(tracker).changes(),
        ) { username, password ->
            Session(username, password).takeIf { username.isNotEmpty() && password.isNotEmpty() }
        }
            .distinctUntilChanged()
    }

    private suspend fun refresh(tracker: ListTracker, session: Session) {
        val savedAccount = lists.value[tracker.id]?.account
        if (savedAccount != null && savedAccount != session.account) save { it - tracker.id }

        try {
            val works = tracker.getListedWorks()
            save { it + (tracker.id to TrackerList(session.account, works)) }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            logcat(LogPriority.WARN, e) { "Couldn't fetch the ${tracker.name} list; keeping the saved one" }
        }
    }

    private suspend fun save(transform: (Map<Long, TrackerList>) -> Map<Long, TrackerList>) {
        saveMutex.withLock {
            val changedLists = transform(lists.value)
            lists.value = changedLists
            file.write(changedLists)
        }
    }

    private data class Session(val account: String, val password: String)
}
