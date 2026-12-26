package minfus.linked

import android.content.Context
import eu.kanade.domain.track.service.TrackPreferences
import eu.kanade.tachiyomi.data.track.DeletableTracker
import eu.kanade.tachiyomi.data.track.Tracker
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.data.track.anilist.Anilist
import eu.kanade.tachiyomi.data.track.myanimelist.MyAnimeList
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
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
    private val myAnimeListUsername = InMemoryPreference("mal username", null, "")
    private val myAnimeListPassword = InMemoryPreference("mal password", null, "")

    /** What AniList answers, or null when it doesn't. */
    private var aniListWorks: List<ListedWork>? = null

    private var myAnimeListWorks: List<ListedWork>? = null

    private val aniList = mockk<Anilist> {
        every { id } returns Anilist.ID
        every { name } returns "AniList"
        coEvery { getListedWorks() } answers { aniListWorks ?: throw IOException("No answer") }
    }
    private val myAnimeList = mockk<MyAnimeList> {
        every { id } returns MyAnimeList.ID
        every { name } returns "MyAnimeList"
        coEvery { getListedWorks() } answers { myAnimeListWorks ?: throw IOException("No answer") }
    }

    /** Logs in to AniList, or out with empty credentials. */
    private fun logIn(account: String, token: String) {
        username.set(account)
        password.set(token)
    }

    private fun logInToMyAnimeList() {
        myAnimeListUsername.set("ana")
        myAnimeListPassword.set("token")
    }

    private fun startedStore(): TrackerListStore = store().also { it.start() }

    private fun store(): TrackerListStore {
        val context = mockk<Context> { every { filesDir } returns this@TrackerListStoreTest.filesDir }
        val trackerManager = mockk<TrackerManager> {
            every { aniList } returns this@TrackerListStoreTest.aniList
            every { myAnimeList } returns this@TrackerListStoreTest.myAnimeList
        }
        val trackPreferences = mockk<TrackPreferences> {
            every { trackUsername(aniList) } returns username
            every { trackPassword(aniList) } returns password
            every { trackUsername(myAnimeList) } returns myAnimeListUsername
            every { trackPassword(myAnimeList) } returns myAnimeListPassword
        }
        return TrackerListStore(context, scope, trackerManager, trackPreferences, Json)
    }

    private suspend fun TrackerListStore.awaitTitles(vararg titles: String) {
        val _ = followedWorks.first { works -> works.map { it.title } == titles.toList() }
    }

    private suspend fun TrackerListStore.awaitStatus(remoteIds: Map<Long, Long>, status: TrackerStatus?) {
        val _ = listedStatuses.first { it.ofLibraryWork(remoteIds) == status }
    }

    // With exactly, MockK waits the whole timeout even once the count is met
    private fun awaitRequests(count: Int) {
        coVerify(timeout = 5_000, atLeast = count) { val _ = aniList.getListedWorks() }
        coVerify(exactly = count) { val _ = aniList.getListedWorks() }
    }

    // Waits, since a save still being written would keep the folder from being deleted
    @AfterEach
    fun tearDown() = runBlocking { scope.coroutineContext.job.cancelAndJoin() }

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
        // Returns once the list is saved, while a started store shows it before
        store().refresh()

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

    private val aniListId = mapOf(Anilist.ID to 1L)
    private val myAnimeListId = mapOf(MyAnimeList.ID to 5L)
    private val ongoing = TrackerStatus.Agreed(PublicationStatus.Ongoing)
    private val onHiatus = TrackerStatus.Agreed(PublicationStatus.OnHiatus)

    @Test
    fun `refreshing brings the new status without a restart`() = runTest {
        logIn("ana", "token")
        aniListWorks = listOf(aniListWork(1, "Solo Leveling", publicationStatus = PublicationStatus.Ongoing))
        val store = startedStore()
        store.awaitStatus(aniListId, ongoing)

        aniListWorks = listOf(aniListWork(1, "Solo Leveling", publicationStatus = PublicationStatus.OnHiatus))
        store.refresh()

        store.awaitStatus(aniListId, onHiatus)
        awaitRequests(2)
    }

    @Test
    fun `refreshing never writes to the trackers`() = runTest {
        logIn("ana", "token")
        logInToMyAnimeList()
        aniListWorks = listOf(aniListWork(1, "Solo Leveling"))
        myAnimeListWorks = listOf(myAnimeListWork(5, "Vagabond"))

        store().refresh()

        // Checked one by one: the store catches what an unexpected call to a mock throws
        coVerify(exactly = 1) { val _ = aniList.getListedWorks() }
        coVerify(exactly = 1) { val _ = myAnimeList.getListedWorks() }
        verifyNoWrites(aniList)
        verifyNoWrites(myAnimeList)
    }

    private fun <T> verifyNoWrites(tracker: T) where T : Tracker, T : DeletableTracker {
        coVerify(exactly = 0) { val _ = tracker.update(any(), any()) }
        coVerify(exactly = 0) { val _ = tracker.bind(any(), any()) }
        // Adds the work to your list when it's missing there
        coVerify(exactly = 0) { val _ = tracker.refresh(any()) }
        coVerify(exactly = 0) { tracker.register(any(), any()) }
        coVerify(exactly = 0) { tracker.delete(any()) }
        coVerify(exactly = 0) { tracker.setRemoteStatus(any(), any()) }
        coVerify(exactly = 0) { tracker.setRemoteLastChapterRead(any(), any()) }
        coVerify(exactly = 0) { tracker.setRemoteScore(any(), any()) }
        coVerify(exactly = 0) { tracker.setRemoteStartDate(any(), any()) }
        coVerify(exactly = 0) { tracker.setRemoteFinishDate(any(), any()) }
        coVerify(exactly = 0) { tracker.setRemotePrivate(any(), any()) }
    }

    @Test
    fun `a refresh cut short keeps the list that arrived and the saved one of the other`() = runTest {
        logIn("ana", "token")
        logInToMyAnimeList()
        aniListWorks = listOf(aniListWork(1, "Solo Leveling", publicationStatus = PublicationStatus.Ongoing))
        myAnimeListWorks = listOf(myAnimeListWork(5, "Vagabond", publicationStatus = PublicationStatus.OnHiatus))
        store().refresh()

        aniListWorks = listOf(aniListWork(1, "Solo Leveling", publicationStatus = PublicationStatus.OnHiatus))
        coEvery { myAnimeList.getListedWorks() } coAnswers { awaitCancellation() }
        val store = store()
        val refresh = launch { store.refresh() }
        store.awaitStatus(aniListId, onHiatus)
        refresh.cancelAndJoin()

        logIn("", "")
        myAnimeListUsername.set("")
        val reopenedStore = startedStore()
        reopenedStore.awaitStatus(aniListId, onHiatus)
        reopenedStore.awaitStatus(myAnimeListId, onHiatus)
    }

    @Test
    fun `refreshing without the app open keeps the list of a tracker that fails`() = runTest {
        logIn("ana", "token")
        logInToMyAnimeList()
        aniListWorks = listOf(aniListWork(1, "Solo Leveling", publicationStatus = PublicationStatus.Ongoing))
        myAnimeListWorks = listOf(myAnimeListWork(5, "Vagabond", publicationStatus = PublicationStatus.OnHiatus))
        store().refresh()

        aniListWorks = listOf(aniListWork(1, "Solo Leveling", publicationStatus = PublicationStatus.OnHiatus))
        myAnimeListWorks = null
        store().refresh()

        aniListWorks = null
        val reopenedStore = startedStore()
        reopenedStore.awaitTitles("Solo Leveling", "Vagabond")
        reopenedStore.awaitStatus(aniListId, onHiatus)
        reopenedStore.awaitStatus(myAnimeListId, onHiatus)
    }

    @Test
    fun `refreshing while logged out requests nothing and keeps the saved status`() = runTest {
        logIn("ana", "token")
        aniListWorks = listOf(aniListWork(1, "Solo Leveling", publicationStatus = PublicationStatus.OnHiatus))
        store().refresh()

        logIn("", "")
        val store = store()
        store.refresh()

        store.awaitStatus(aniListId, onHiatus)
        awaitRequests(1)
    }

    @Test
    fun `a list that arrives after its session ended isn't saved`() = runTest {
        logIn("ana", "token")
        aniListWorks = listOf(aniListWork(1, "Solo Leveling"))
        store().refresh()

        coEvery { aniList.getListedWorks() } answers {
            logIn("", "")
            listOf(aniListWork(2, "Vagabond"))
        }
        val store = store()
        store.refresh()

        store.awaitTitles("Solo Leveling")
    }

    @Test
    fun `lists saved before the status was read keep their marks and give no status`() = runTest {
        logIn("ana", "token")
        aniListWorks = listOf(aniListWork(1, "Solo Leveling", publicationStatus = null))
        store().refresh()
        // Defaults aren't written, so this is the file an earlier version left
        File(filesDir, "minfus/tracker_lists.json").readText() shouldNotContain "publicationStatus"

        logIn("", "")
        val store = startedStore()

        store.awaitTitles("Solo Leveling")
        store.awaitStatus(aniListId, null)
    }
}
