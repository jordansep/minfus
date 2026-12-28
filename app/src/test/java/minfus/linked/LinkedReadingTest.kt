package minfus.linked

import eu.kanade.domain.source.interactor.GetIncognitoState
import eu.kanade.domain.track.service.TrackPreferences
import eu.kanade.tachiyomi.data.track.Tracker
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.data.track.anilist.Anilist
import eu.kanade.tachiyomi.data.track.myanimelist.MyAnimeList
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import tachiyomi.domain.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.chapter.interactor.UpdateChapter
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.chapter.model.ChapterUpdate
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.track.interactor.GetTracks
import tachiyomi.domain.track.interactor.UpsertTrack
import tachiyomi.domain.track.model.Track
import java.io.IOException
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import eu.kanade.tachiyomi.data.database.models.Track as DbTrack

class LinkedReadingTest {

    private val page = Manga.create().copy(id = PAGE_ID, source = PAGE_SOURCE, url = "/page")
    private val work = TitleEntry(
        mangaId = WORK_ID,
        page = PageRef(sourceId = 2L, url = "/work"),
        title = "Work",
        titles = listOf("Work"),
        chapter = null,
        remoteIds = emptyMap(),
        savedAt = Manga.UNKNOWN_FAVORITE_AT,
    )

    /** What each tracker's site holds, by tracker id; concurrent, since trackers are refreshed and raised in parallel. */
    private val remoteChapters = ConcurrentHashMap<Long, Double>()
    private val savedChapters = mutableMapOf<Long, Double>()
    private val failingTrackers = mutableSetOf<Long>()
    private var entryChapters = emptyList<Chapter>()
    private var pageChapters = emptyList<Chapter>()
    private var isIncognito = false
    private var isLinked = true

    /** The ids of the chapters marked read; a test chapter's id is its number. */
    private val markedChapterIds = Collections.synchronizedList(mutableListOf<Long>())

    /** How long a refresh takes, so overlapping calls can interleave. */
    private var refreshDelay = 0L

    /** The trackers on which you're rereading the work. */
    private val rereadingTrackers = mutableSetOf<Long>()

    /** How long writing a chapter takes, by chapter. */
    private val writeDelays = mutableMapOf<Double, Long>()

    private val aniList = tracker<Anilist>(ANILIST_ID)
    private val myAnimeList = tracker<MyAnimeList>(MYANIMELIST_ID)
    private val trackPreferences = TrackPreferences(InMemoryPreferenceStore())

    private val linkedReading = LinkedReading(
        linkStore = mockk { every { linkedWork(page) } answers { work.takeIf { isLinked } } },
        trackerManager = mockk {
            every { aniList } returns this@LinkedReadingTest.aniList
            every { myAnimeList } returns this@LinkedReadingTest.myAnimeList
            every { get(ANILIST_ID) } returns this@LinkedReadingTest.aniList
            every { get(MYANIMELIST_ID) } returns this@LinkedReadingTest.myAnimeList
        },
        trackPreferences = trackPreferences,
        getIncognitoState = mockk { coEvery { await(PAGE_SOURCE) } answers { isIncognito } },
        getTracks = mockk {
            coEvery { await(WORK_ID) } answers
                { savedChapters.map { (trackerId, chapter) -> track(trackerId, chapter) } }
            every { subscribe(WORK_ID) } answers
                { flowOf(savedChapters.map { (trackerId, chapter) -> track(trackerId, chapter) }) }
        },
        upsertTrack = mockk(relaxed = true),
        getChaptersByMangaId = mockk {
            coEvery { await(WORK_ID, any()) } answers { entryChapters }
            coEvery { await(PAGE_ID, any()) } answers { pageChapters }
        },
        getMangaWithChapters = mockk {
            coEvery { subscribe(WORK_ID, any()) } answers { flowOf(Manga.create() to entryChapters) }
        },
        updateChapter = mockk {
            coEvery { awaitAll(any()) } answers {
                firstArg<List<ChapterUpdate>>().forEach { update ->
                    update.read shouldBe true
                    markedChapterIds.add(update.id)
                }
            }
        },
    )

    private inline fun <reified T : Tracker> tracker(trackerId: Long): T = mockk<T> {
        every { id } returns trackerId
        every { name } returns "Tracker $trackerId"
        every { isLoggedIn } returns true
        every { getRereadingStatus() } returns REREADING_STATUS
        coEvery { refresh(any()) } coAnswers {
            delay(refreshDelay)
            if (trackerId in failingTrackers) throw IOException("No answer")
            firstArg<DbTrack>().apply {
                last_chapter_read = remoteChapters.getValue(trackerId)
                if (trackerId in rereadingTrackers) status = REREADING_STATUS
            }
        }
        coEvery { update(any(), any()) } coAnswers {
            delay(writeDelays[firstArg<DbTrack>().last_chapter_read] ?: 0L)
            remoteChapters[trackerId] = firstArg<DbTrack>().last_chapter_read
            firstArg()
        }
    }

    private fun track(trackerId: Long, chapter: Double) = Track(
        id = trackerId,
        mangaId = WORK_ID,
        trackerId = trackerId,
        remoteId = trackerId,
        libraryId = null,
        title = "Work",
        lastChapterRead = chapter,
        totalChapters = 0,
        status = 0,
        score = 0.0,
        remoteUrl = "",
        startDate = null,
        finishDate = null,
        private = false,
    )

    private fun trackersAt(aniListChapter: Double, myAnimeListChapter: Double) {
        remoteChapters[ANILIST_ID] = aniListChapter
        remoteChapters[MYANIMELIST_ID] = myAnimeListChapter
        savedChapters.putAll(remoteChapters)
    }

    private fun chapter(number: Int, read: Boolean) =
        Chapter.create().copy(id = number.toLong(), number = "$number", name = "Chapter $number", read = read)

    private fun chapters(upTo: Int, readUpTo: Int = 0) = (1..upTo).map { chapter(it, read = it <= readUpTo) }

    private fun markedNumbers() = markedChapterIds.map { it.toDouble() }

    private fun numbers(range: IntRange) = range.map { it.toDouble() }

    @Test
    fun `opening with uneven trackers marks up to the furthest and raises the one behind`() = runTest {
        trackersAt(aniListChapter = 57.0, myAnimeListChapter = 55.0)
        entryChapters = chapters(upTo = 60, readUpTo = 30)
        pageChapters = chapters(upTo = 60)

        val _ = linkedReading.onPageOpened(page)

        markedNumbers() shouldBe numbers(1..57)
        remoteChapters shouldBe mapOf(ANILIST_ID to 57.0, MYANIMELIST_ID to 57.0)
        coVerify(exactly = 0) { val _ = aniList.update(any(), any()) }
    }

    @Test
    fun `opening leaves a tracker you're rereading on where it is`() = runTest {
        trackersAt(aniListChapter = 5.0, myAnimeListChapter = 55.0)
        rereadingTrackers += ANILIST_ID
        entryChapters = chapters(upTo = 60, readUpTo = 60)
        pageChapters = chapters(upTo = 60)

        val _ = linkedReading.onPageOpened(page)

        remoteChapters shouldBe mapOf(ANILIST_ID to 5.0, MYANIMELIST_ID to 60.0)
    }

    @Test
    fun `reading during a reread raises it to the chapter you finished`() = runTest {
        trackersAt(aniListChapter = 5.0, myAnimeListChapter = 60.0)
        rereadingTrackers += ANILIST_ID
        entryChapters = chapters(upTo = 60, readUpTo = 60)

        linkedReading.onChapterRead(page, chapter(6, read = false))

        remoteChapters shouldBe mapOf(ANILIST_ID to 6.0, MYANIMELIST_ID to 60.0)
    }

    @Test
    fun `opening without trackers marks up to your entry`() = runTest {
        entryChapters = chapters(upTo = 60, readUpTo = 30)
        pageChapters = chapters(upTo = 60)

        val _ = linkedReading.onPageOpened(page)

        markedNumbers() shouldBe numbers(1..30)
    }

    @Test
    fun `opening with your entry ahead raises both trackers to it`() = runTest {
        trackersAt(aniListChapter = 57.0, myAnimeListChapter = 57.0)
        entryChapters = chapters(upTo = 70, readUpTo = 60)
        pageChapters = chapters(upTo = 70)

        val _ = linkedReading.onPageOpened(page)

        markedNumbers() shouldBe numbers(1..60)
        remoteChapters shouldBe mapOf(ANILIST_ID to 60.0, MYANIMELIST_ID to 60.0)
    }

    @Test
    fun `a tracker that doesn't answer counts with its saved progress and isn't written`() = runTest {
        trackersAt(aniListChapter = 57.0, myAnimeListChapter = 55.0)
        failingTrackers += ANILIST_ID
        pageChapters = chapters(upTo = 60)

        val _ = linkedReading.onPageOpened(page)

        markedNumbers() shouldBe numbers(1..57)
        remoteChapters[MYANIMELIST_ID] shouldBe 57.0
        coVerify(exactly = 0) { val _ = aniList.update(any(), any()) }
    }

    @Test
    fun `a page below your progress marks nothing and says how far it goes`() = runTest {
        trackersAt(aniListChapter = 57.0, myAnimeListChapter = 57.0)
        pageChapters = chapters(upTo = 50)

        linkedReading.onPageOpened(page) shouldBe OpeningOutcome.PageBehind(pageMax = 50.0, progress = 57.0)

        markedChapterIds.shouldBeEmpty()
    }

    @Test
    fun `incognito opening marks nothing and doesn't ask the trackers`() = runTest {
        trackersAt(aniListChapter = 57.0, myAnimeListChapter = 55.0)
        pageChapters = chapters(upTo = 60)
        isIncognito = true

        linkedReading.onPageOpened(page) shouldBe OpeningOutcome.Nothing

        markedChapterIds.shouldBeEmpty()
        coVerify(exactly = 0) { val _ = myAnimeList.refresh(any()) }
        coVerify(exactly = 0) { val _ = myAnimeList.update(any(), any()) }
    }

    @Test
    fun `with automatic tracker updates off opening marks from saved progress and asks no tracker`() = runTest {
        trackPreferences.autoUpdateTrack.set(false)
        trackersAt(aniListChapter = 57.0, myAnimeListChapter = 55.0)
        pageChapters = chapters(upTo = 60)

        val _ = linkedReading.onPageOpened(page)

        markedNumbers() shouldBe numbers(1..57)
        verifyNoTrackerRequests()
    }

    @Test
    fun `with automatic tracker updates off reading marks your entry and asks no tracker`() = runTest {
        trackPreferences.autoUpdateTrack.set(false)
        trackersAt(aniListChapter = 57.0, myAnimeListChapter = 57.0)
        entryChapters = chapters(upTo = 60, readUpTo = 57)

        linkedReading.onChapterRead(page, chapter(58, read = true))

        markedNumbers() shouldBe listOf(58.0)
        verifyNoTrackerRequests()
    }

    private fun verifyNoTrackerRequests() {
        for (tracker in listOf(aniList, myAnimeList)) {
            coVerify(exactly = 0) { val _ = tracker.refresh(any()) }
            coVerify(exactly = 0) { val _ = tracker.update(any(), any()) }
        }
    }

    @Test
    fun `an unlinked page marks nothing`() = runTest {
        trackersAt(aniListChapter = 57.0, myAnimeListChapter = 55.0)
        pageChapters = chapters(upTo = 60)
        isLinked = false

        linkedReading.onPageOpened(page) shouldBe OpeningOutcome.Nothing

        markedChapterIds.shouldBeEmpty()
    }

    @Test
    fun `reading a chapter on the page marks your entry and raises both trackers`() = runTest {
        trackersAt(aniListChapter = 57.0, myAnimeListChapter = 57.0)
        entryChapters = chapters(upTo = 60, readUpTo = 57)

        linkedReading.onChapterRead(page, chapter(58, read = true))

        markedNumbers() shouldBe listOf(58.0)
        remoteChapters shouldBe mapOf(ANILIST_ID to 58.0, MYANIMELIST_ID to 58.0)
    }

    @Test
    fun `rereading an earlier chapter changes nothing`() = runTest {
        trackersAt(aniListChapter = 58.0, myAnimeListChapter = 58.0)
        entryChapters = chapters(upTo = 60, readUpTo = 58)

        linkedReading.onChapterRead(page, chapter(40, read = true))

        markedChapterIds.shouldBeEmpty()
        remoteChapters shouldBe mapOf(ANILIST_ID to 58.0, MYANIMELIST_ID to 58.0)
    }

    @Test
    fun `a tracker ahead on its site is never lowered, whatever was saved`() = runTest {
        trackersAt(aniListChapter = 50.0, myAnimeListChapter = 50.0)
        remoteChapters[ANILIST_ID] = 60.0
        entryChapters = chapters(upTo = 60, readUpTo = 57)

        linkedReading.onChapterRead(page, chapter(58, read = true))

        remoteChapters shouldBe mapOf(ANILIST_ID to 60.0, MYANIMELIST_ID to 58.0)
    }

    @Test
    fun `two overlapping reads never lower a tracker`() = runTest {
        trackersAt(aniListChapter = 57.0, myAnimeListChapter = 57.0)
        entryChapters = chapters(upTo = 60, readUpTo = 57)
        refreshDelay = 10
        // The earlier chapter's write lands last, as a slow request would
        writeDelays[58.0] = 30

        val laterChapter = launch { linkedReading.onChapterRead(page, chapter(59, read = true)) }
        val earlierChapter = launch { linkedReading.onChapterRead(page, chapter(58, read = true)) }
        laterChapter.join()
        earlierChapter.join()

        remoteChapters shouldBe mapOf(ANILIST_ID to 59.0, MYANIMELIST_ID to 59.0)
    }

    @Test
    fun `opening refreshes each tracker exactly once`() = runTest {
        trackersAt(aniListChapter = 57.0, myAnimeListChapter = 55.0)
        pageChapters = chapters(upTo = 60)

        val _ = linkedReading.onPageOpened(page)

        coVerify(exactly = 1) { val _ = aniList.refresh(any()) }
        coVerify(exactly = 1) { val _ = myAnimeList.refresh(any()) }
    }

    @Test
    fun `a fractional progress doesn't rewrite trackers at its whole chapter`() = runTest {
        trackersAt(aniListChapter = 57.0, myAnimeListChapter = 57.0)
        entryChapters = chapters(upTo = 57, readUpTo = 57) + halfChapter(read = true)
        pageChapters = chapters(upTo = 60)

        val _ = linkedReading.onPageOpened(page)

        markedNumbers() shouldBe numbers(1..57)
        coVerify(exactly = 0) { val _ = aniList.update(any(), any()) }
        coVerify(exactly = 0) { val _ = myAnimeList.update(any(), any()) }
    }

    @Test
    fun `marking up to a saved progress asks no tracker`() = runTest {
        trackersAt(aniListChapter = 57.0, myAnimeListChapter = 55.0)
        pageChapters = chapters(upTo = 60, readUpTo = 58)

        linkedReading.markUpTo(page, progress = 59.0)

        markedNumbers() shouldBe listOf(59.0)
        verifyNoTrackerRequests()
    }

    @Test
    fun `marking up to a progress past the page marks nothing`() = runTest {
        pageChapters = chapters(upTo = 50)

        linkedReading.markUpTo(page, progress = 57.0)

        markedChapterIds.shouldBeEmpty()
    }

    @Test
    fun `incognito marking up to a progress marks nothing`() = runTest {
        pageChapters = chapters(upTo = 60)
        isIncognito = true

        linkedReading.markUpTo(page, progress = 57.0)

        markedChapterIds.shouldBeEmpty()
    }

    @Test
    fun `saved progress is the furthest of the stored trackers and your entry`() = runTest {
        trackersAt(aniListChapter = 57.0, myAnimeListChapter = 55.0)
        entryChapters = chapters(upTo = 60, readUpTo = 59)

        linkedReading.savedProgress(WORK_ID).first() shouldBe 59.0
        verifyNoTrackerRequests()
    }

    private fun halfChapter(read: Boolean) =
        Chapter.create().copy(id = 575L, number = "57.5", name = "Chapter 57.5", read = read)

    private companion object {
        const val MYANIMELIST_ID = 1L
        const val ANILIST_ID = 2L
        const val WORK_ID = 1L
        const val PAGE_ID = 100L
        const val REREADING_STATUS = 6L
        const val PAGE_SOURCE = 10L
    }
}
