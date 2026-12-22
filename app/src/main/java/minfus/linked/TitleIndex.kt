package minfus.linked

import android.content.Context
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.network.GET
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.network.POST
import eu.kanade.tachiyomi.network.awaitSuccess
import eu.kanade.tachiyomi.network.jsonMime
import eu.kanade.tachiyomi.network.parseAs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import logcat.LogPriority
import mihon.core.metro.AppCoroutineScope
import okhttp3.Headers.Companion.headersOf
import okhttp3.RequestBody.Companion.toRequestBody
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.track.interactor.GetTracksPerManga
import tachiyomi.domain.track.model.Track
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Keeps every title the library works are known by, so browse lists of any extension can be checked against them
 * while scrolling without touching the database or the network.
 */
@Inject
@SingleIn(AppScope::class)
class TitleIndex(
    context: Context,
    @AppCoroutineScope private val scope: CoroutineScope,
    private val getLibraryManga: GetLibraryManga,
    private val getTracksPerManga: GetTracksPerManga,
    private val trackerManager: TrackerManager,
    // Lazy, as in App: the HTTP client is only built once a fetch actually runs
    private val networkHelper: Lazy<NetworkHelper>,
    private val json: Json,
) {

    val matcher: StateFlow<TitleMatcher>
        field = MutableStateFlow(TitleMatcher.EMPTY)

    // A Minfus file rather than a table, so Mihon's database schema and migrations stay untouched
    private val cacheFile = File(context.filesDir, "minfus/tracker_titles.json")

    /** AniList and MyAnimeList titles by [cacheKey]. */
    private val trackerTitles = MutableStateFlow<Map<String, List<String>>>(emptyMap())

    private val isStarted = AtomicBoolean(false)

    private val fetchMutex = Mutex()

    // Only touched under fetchMutex. A request that failed is retried on the next app start
    private val requestedKeys = mutableSetOf<String>()

    private val trackerIds = setOf(trackerManager.aniList.id, trackerManager.myAnimeList.id)

    /** Builds the index and keeps it up to date. Only the first call does anything, however often it's called. */
    fun start() {
        if (!isStarted.compareAndSet(false, true)) return

        scope.launch {
            trackerTitles.value = readCache()

            combine(getLibraryManga.subscribe(), getTracksPerManga.subscribe(), ::toTrackedWorks)
                // Logging in fetches the MyAnimeList titles skipped while logged out, such as after restoring a backup
                .combine(trackerManager.myAnimeList.isLoggedInFlow) { works, _ -> works }
                .onEach { works -> scope.launch { fetchMissingTitles(works) } }
                .combine(trackerTitles, ::toEntries)
                .distinctUntilChanged()
                .collect { entries -> matcher.value = TitleMatcher(entries) }
        }
    }

    private fun toTrackedWorks(library: List<LibraryManga>, tracksPerManga: Map<Long, List<Track>>): List<TrackedWork> {
        return library.map { libraryManga ->
            TrackedWork(
                manga = libraryManga.manga,
                tracks = tracksPerManga[libraryManga.id].orEmpty().filter { it.trackerId in trackerIds },
            )
        }
    }

    private fun toEntries(works: List<TrackedWork>, titlesByKey: Map<String, List<String>>): List<TitleEntry> {
        return works.map { work ->
            val trackTitles = work.tracks.flatMap { track ->
                listOf(track.title) + titlesByKey[cacheKey(track.trackerId, track.remoteId)].orEmpty()
            }
            TitleEntry(
                mangaId = work.manga.id,
                page = work.manga.toPageRef(),
                title = work.manga.title,
                titles = (listOf(work.manga.title) + work.manga.altTitles + trackTitles).toSet(),
                chapter = furthestChapter(work.tracks.map { it.lastChapterRead }),
                remoteIds = work.tracks.associate { it.trackerId to it.remoteId },
                savedAt = work.manga.favoriteAt ?: Manga.UNKNOWN_FAVORITE_AT,
            )
        }
    }

    private suspend fun fetchMissingTitles(works: List<TrackedWork>) {
        fetchMutex.withLock {
            val missingTracks = works
                .flatMap { it.tracks }
                .distinctBy { cacheKey(it.trackerId, it.remoteId) }
                .filter { track ->
                    val key = cacheKey(track.trackerId, track.remoteId)
                    key !in trackerTitles.value && key !in requestedKeys
                }
            if (missingTracks.isEmpty()) return

            val (aniListTracks, myAnimeListTracks) = missingTracks.partition {
                it.trackerId == trackerManager.aniList.id
            }
            saveFetchedTitles(fetchAniListTitles(aniListTracks.map { it.remoteId }))
            fetchMyAnimeListTitles(myAnimeListTracks.map { it.remoteId })
        }
    }

    private suspend fun fetchAniListTitles(remoteIds: List<Long>): Map<String, List<String>> {
        val trackerId = trackerManager.aniList.id
        return remoteIds
            .chunked(ANILIST_PAGE_SIZE)
            .flatMap { pageIds ->
                requestedKeys += pageIds.map { cacheKey(trackerId, it) }
                try {
                    requestAniListMedia(pageIds).map { media -> cacheKey(trackerId, media.id) to media.titles() }
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    logcat(LogPriority.WARN, e) { "Couldn't fetch AniList titles" }
                    emptyList()
                }
            }
            .toMap()
    }

    private suspend fun requestAniListMedia(remoteIds: List<Long>): List<AniListMedia> {
        val body = buildJsonObject {
            put("query", ANILIST_QUERY)
            putJsonObject("variables") {
                put("ids", JsonArray(remoteIds.map { JsonPrimitive(it) }))
            }
        }
        val request = POST(ANILIST_URL, body = body.toString().toRequestBody(jsonMime))
        return with(json) {
            networkHelper.value.client.newCall(request)
                .awaitSuccess()
                .parseAs<AniListResponse>()
                .data
                .page
                .media
        }
    }

    /** Saves after each request, so titles fetched before the process dies aren't asked for again. */
    private suspend fun fetchMyAnimeListTitles(remoteIds: List<Long>) {
        val myAnimeList = trackerManager.myAnimeList
        // Read-only: refreshing the token is left to MyAnimeList's own interceptor
        val accessToken = myAnimeList.loadOAuth()
            ?.takeIf { myAnimeList.isLoggedIn && !it.isExpired() }
            ?.accessToken
            ?: return
        val headers = headersOf("Authorization", "Bearer $accessToken")

        remoteIds.forEach { remoteId ->
            val key = cacheKey(myAnimeList.id, remoteId)
            requestedKeys += key
            try {
                val request = GET("$MYANIMELIST_URL/$remoteId?fields=alternative_titles", headers)
                val manga = with(json) {
                    networkHelper.value.client.newCall(request)
                        .awaitSuccess()
                        .parseAs<MyAnimeListManga>()
                }
                saveFetchedTitles(mapOf(key to manga.titles()))
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                logcat(LogPriority.WARN, e) { "Couldn't fetch MyAnimeList titles of $remoteId" }
            }
        }
    }

    private fun saveFetchedTitles(fetchedTitles: Map<String, List<String>>) {
        if (fetchedTitles.isEmpty()) return

        trackerTitles.update { it + fetchedTitles }
        writeCache(trackerTitles.value)
    }

    private fun readCache(): Map<String, List<String>> {
        if (!cacheFile.exists()) return emptyMap()
        return try {
            json.decodeFromString(cacheFile.readText())
        } catch (e: Exception) {
            logcat(LogPriority.WARN, e) { "Couldn't read the tracker title cache" }
            emptyMap()
        }
    }

    private fun writeCache(titlesByKey: Map<String, List<String>>) {
        val tempFile = File("${cacheFile.path}.tmp")
        try {
            cacheFile.parentFile?.mkdirs()
            tempFile.writeText(json.encodeToString(titlesByKey))
            // Replaces the cache in one step, so a process death mid-write never leaves it half written
            Files.move(tempFile.toPath(), cacheFile.toPath(), StandardCopyOption.ATOMIC_MOVE)
        } catch (e: IOException) {
            logcat(LogPriority.WARN, e) { "Couldn't write the tracker title cache" }
        }
    }

    private fun cacheKey(trackerId: Long, remoteId: Long) = "$trackerId:$remoteId"

    private class TrackedWork(
        val manga: Manga,
        val tracks: List<Track>,
    )

    private companion object {
        const val ANILIST_URL = "https://graphql.anilist.co"
        const val ANILIST_PAGE_SIZE = 50
        const val ANILIST_QUERY = "query(\$ids:[Int]){Page(perPage:$ANILIST_PAGE_SIZE){" +
            "media(id_in:\$ids,type:MANGA){id title{romaji english native userPreferred} synonyms}}}"
        const val MYANIMELIST_URL = "https://api.myanimelist.net/v2/manga"
    }
}

@Serializable
private class AniListResponse(val data: AniListData)

@Serializable
private class AniListData(@SerialName("Page") val page: AniListPage)

@Serializable
private class AniListPage(val media: List<AniListMedia>)

@Serializable
private class AniListMedia(
    val id: Long,
    val title: AniListTitle,
    val synonyms: List<String>?,
) {
    fun titles(): List<String> {
        val mainTitles = listOfNotNull(title.romaji, title.english, title.native, title.userPreferred)
        return (mainTitles + synonyms.orEmpty()).distinct()
    }
}

@Serializable
private class AniListTitle(
    val romaji: String?,
    val english: String?,
    val native: String?,
    val userPreferred: String?,
)

@Serializable
private class MyAnimeListManga(
    val title: String,
    @SerialName("alternative_titles")
    val alternativeTitles: MyAnimeListAlternativeTitles?,
) {
    fun titles(): List<String> {
        val mainTitles = listOfNotNull(title, alternativeTitles?.en, alternativeTitles?.ja)
        return (mainTitles + alternativeTitles?.synonyms.orEmpty()).distinct()
    }
}

@Serializable
private class MyAnimeListAlternativeTitles(
    val synonyms: List<String>?,
    val en: String?,
    val ja: String?,
)
