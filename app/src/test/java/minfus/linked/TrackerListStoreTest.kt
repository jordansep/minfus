package minfus.linked

import android.content.Context
import eu.kanade.domain.track.service.TrackPreferences
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.data.track.anilist.Anilist
import eu.kanade.tachiyomi.data.track.myanimelist.MyAnimeList
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import tachiyomi.core.common.preference.InMemoryPreferenceStore.InMemoryPreference
import java.io.File
import java.io.IOException

class TrackerListStoreTest {

    @TempDir
    lateinit var filesDir: File

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val username = InMemoryPreference("username", null, "")
    private val password = InMemoryPreference("password", null, "")

    /** What AniList answers, or null when it doesn't. */
    private var aniListWorks: List<ListedWork>? = null

    private val aniList = mockk<Anilist> {
        every { id } returns Anilist.ID
        every { name } returns "AniList"
        coEvery { getListedWorks() } answers { aniListWorks ?: throw IOException("No answer") }
    }
    private val myAnimeList = mockk<MyAnimeList> {
        every { id } returns MyAnimeList.ID
        every { name } returns "MyAnimeList"
        coEvery { getListedWorks() } throws IOException("Logged out")
    }

    /** Logs in to AniList, or out with empty credentials. */
    private fun logIn(account: String, token: String) {
        username.set(account)
        password.set(token)
    }

    private fun startedStore(): TrackerListStore {
        val context = mockk<Context> { every { filesDir } returns this@TrackerListStoreTest.filesDir }
        val trackerManager = mockk<TrackerManager> {
            every { aniList } returns this@TrackerListStoreTest.aniList
            every { myAnimeList } returns this@TrackerListStoreTest.myAnimeList
        }
        val loggedOut = InMemoryPreference("logged out", null, "")
        val trackPreferences = mockk<TrackPreferences> {
            every { trackUsername(aniList) } returns username
            every { trackPassword(aniList) } returns password
            every { trackUsername(myAnimeList) } returns loggedOut
            every { trackPassword(myAnimeList) } returns loggedOut
        }
        return TrackerListStore(context, scope, trackerManager, trackPreferences, Json).also { it.start() }
    }

    private suspend fun TrackerListStore.awaitTitles(vararg titles: String) {
        val _ = followedWorks.first { works -> works.map { it.title } == titles.toList() }
    }

    private fun awaitRequests(count: Int) = coVerify(timeout = 5_000, exactly = count) {
        val _ = aniList.getListedWorks()
    }

    @AfterEach
    fun tearDown() = scope.cancel()

    @Test
    fun `the lists are requested once on start, however much is matched after`() = runTest {
        logIn("ana", "token")
        aniListWorks = listOf(aniListWork(1, "Solo Leveling"))

        val store = startedStore()
        store.start()
        store.awaitTitles("Solo Leveling")
        val matcher = matcherOf(emptyList(), store.followedWorks.first())
        repeat(100) { matcher.matchFollowed("Page $it") shouldBe null }

        awaitRequests(1)
        coVerify(exactly = 0) { val _ = myAnimeList.getListedWorks() }
    }

    @Test
    fun `without an answer or a session the last whole list is used`() = runTest {
        logIn("ana", "token")
        aniListWorks = listOf(aniListWork(1, "Solo Leveling"))
        startedStore().awaitTitles("Solo Leveling")

        aniListWorks = null
        val storeWithoutAnswer = startedStore()
        awaitRequests(2)
        storeWithoutAnswer.awaitTitles("Solo Leveling")

        logIn("", "")
        startedStore().awaitTitles("Solo Leveling")
    }

    @Test
    fun `another account's list is dropped even when the new one doesn't arrive`() = runTest {
        logIn("ana", "token")
        aniListWorks = listOf(aniListWork(1, "Solo Leveling"))
        val store = startedStore()
        store.awaitTitles("Solo Leveling")

        aniListWorks = null
        logIn("", "")
        logIn("beto", "other token")
        store.awaitTitles()

        aniListWorks = listOf(aniListWork(2, "Vagabond"))
        startedStore().awaitTitles("Vagabond")
    }

    @Test
    fun `logging in again to the same account requests its list`() = runTest {
        logIn("ana", "expired token")
        val store = startedStore()
        awaitRequests(1)
        store.followedWorks.first() shouldBe emptyList()

        aniListWorks = listOf(aniListWork(1, "Solo Leveling"))
        logIn("ana", "new token")
        store.awaitTitles("Solo Leveling")
    }
}
