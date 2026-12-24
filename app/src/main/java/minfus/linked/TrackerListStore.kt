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
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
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
 * Keeps your AniList and MyAnimeList lists on the phone. They're requested when the app starts, when you log in and
 * when the library updates, never while browsing.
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
    private val fileMutex = Mutex()

    // Only touched under fileMutex
    private var isLoaded = false

    private val trackers: List<ListTracker> get() = listOf(trackerManager.aniList, trackerManager.myAnimeList)

    /** The works in your lists, those in both of them joined. */
    val followedWorks: Flow<List<FollowedWork>> = lists
        .map { savedLists -> joinLists(savedLists.values.flatMap { it.works }) }

    /** The publication status of the works in your lists. */
    val listedStatuses: StateFlow<ListedStatuses> = lists
        .map { savedLists -> ListedStatuses(savedLists.values.flatMap { it.works }) }
        .stateIn(scope, SharingStarted.Eagerly, ListedStatuses.EMPTY)

    /** Reads the saved lists and requests them again. Only the first call does anything, however often it's called. */
    fun start() {
        if (!isStarted.compareAndSet(false, true)) return

        scope.launch(Dispatchers.IO) {
            load()
            trackers.forEach { tracker ->
                launch {
                    sessions(tracker).collectLatest { session -> session?.let { refreshList(tracker, it) } }
                }
            }
        }
    }

    /**
     * Requests the lists again, even if [start] was never called. A tracker that fails or is logged out keeps its saved
     * list.
     */
    suspend fun refresh() = withContext(Dispatchers.IO) {
        load()
        trackers.forEach { tracker ->
            launch { currentSession(tracker)?.let { session -> refreshList(tracker, session) } }
        }
    }

    /** Reads the file once. Saving before that would erase the list of the tracker that isn't being saved. */
    private suspend fun load() {
        fileMutex.withLock {
            if (isLoaded) return
            file.read()?.let { lists.value = it }
            isLoaded = true
        }
    }

    /** The current login, or null while logged out. Logging in again gives a new one, even to the same account. */
    private fun sessions(tracker: ListTracker): Flow<Session?> {
        return combine(
            trackPreferences.trackUsername(tracker).changes(),
            trackPreferences.trackPassword(tracker).changes(),
            ::sessionOf,
        )
            .distinctUntilChanged()
    }

    private fun currentSession(tracker: ListTracker): Session? = sessionOf(
        username = trackPreferences.trackUsername(tracker).get(),
        password = trackPreferences.trackPassword(tracker).get(),
    )

    private fun sessionOf(username: String, password: String): Session? {
        return Session(username, password).takeIf { username.isNotEmpty() && password.isNotEmpty() }
    }

    private suspend fun refreshList(tracker: ListTracker, session: Session) {
        val savedAccount = lists.value[tracker.id]?.account
        if (savedAccount != null && savedAccount != session.account) save(tracker, session) { it - tracker.id }

        try {
            val works = tracker.getListedWorks()
            save(tracker, session) { it + (tracker.id to TrackerList(session.account, works)) }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            logcat(LogPriority.WARN, e) { "Couldn't fetch the ${tracker.name} list; keeping the saved one" }
        }
    }

    /** Saves what [session] brought, unless you've logged out or in again since. */
    private suspend fun save(
        tracker: ListTracker,
        session: Session,
        transform: (Map<Long, TrackerList>) -> Map<Long, TrackerList>,
    ) {
        fileMutex.withLock {
            if (currentSession(tracker) != session) return
            val changedLists = transform(lists.value)
            lists.value = changedLists
            file.write(changedLists)
        }
    }

    private data class Session(val account: String, val password: String)
}
