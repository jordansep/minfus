package minfus.linked

import android.content.Context
import android.widget.Toast
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.data.track.anilist.Anilist
import eu.kanade.tachiyomi.data.track.myanimelist.MyAnimeList
import eu.kanade.tachiyomi.util.system.toast
import io.kotest.matchers.shouldBe
import io.mockk.MockKAnswerScope
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json
import mihon.domain.source.interactor.UpdateMangaFromRemote
import mihon.domain.source.models.RemoteMangaUpdate
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.chapter.model.ChapterUpdate
import tachiyomi.domain.chapter.model.NoChaptersException
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.track.model.Track
import tachiyomi.i18n.MR
import java.io.File
import java.io.IOException
import kotlin.time.Clock

@OptIn(ExperimentalCoroutinesApi::class)
class AddListedWorkTest {

    @TempDir
    lateinit var filesDir: File

    private val manga = Manga.create().copy(
        id = 1,
        source = 2,
        url = "/hero",
        title = "The Hero",
        favoriteAt = Clock.System.now(),
    )

    /** What each list has for a work now, by tracker; a tracker missing here doesn't answer. */
    private val currentTracks = mutableMapOf<Long, Track?>()
    private var savedTracks = emptyList<Track>()
    private var storedManga = manga
    private var chapters = emptyList<Chapter>()
    private val markedNumbers = mutableListOf<Double>()
    private val notices = mutableListOf<List<Any>>()

    // Strict mocks: binding, updating or refreshing, which can write to a list, fails the test
    private val aniList = mockk<Anilist> {
        every { id } returns Anilist.ID
        every { name } returns "AniList"
        every { isLoggedIn } returns true
        coEvery { findListedTrack(any()) } answers { currentTrack(Anilist.ID) }
    }
    private val myAnimeList = mockk<MyAnimeList> {
        every { id } returns MyAnimeList.ID
        every { name } returns "MyAnimeList"
        every { isLoggedIn } returns true
        coEvery { findListedTrack(any()) } answers { currentTrack(MyAnimeList.ID) }
    }
    private val manager = mockk<TrackerManager> {
        every { aniList } returns this@AddListedWorkTest.aniList
        every { myAnimeList } returns this@AddListedWorkTest.myAnimeList
        every { get(Anilist.ID) } returns this@AddListedWorkTest.aniList
        every { get(MyAnimeList.ID) } returns this@AddListedWorkTest.myAnimeList
    }
    private val context = mockk<Context> { every { filesDir } answers { this@AddListedWorkTest.filesDir } }
    private val updateMangaFromRemote = mockk<UpdateMangaFromRemote>()

    private fun currentTrack(trackerId: Long): Track? {
        if (trackerId !in currentTracks) throw IOException("No answer")
        return currentTracks[trackerId]
    }

    private fun pendingPages() = PendingPages(
        context = context,
        trackerManager = manager,
        getTracks = mockk { coEvery { await(manga.id) } answers { savedTracks } },
        getChaptersByMangaId = mockk { coEvery { await(manga.id, any()) } answers { chapters } },
        updateChapter = mockk {
            coEvery { awaitAll(any()) } answers {
                markedNumbers += firstArg<List<ChapterUpdate>>().map { it.id.toDouble() }
            }
        },
        json = Json,
    )

    private fun addListedWork(scope: CoroutineScope = mockk()) = AddListedWork(
        scope = scope,
        titleIndex = mockk(),
        linkStore = mockk(),
        pendingPages = pendingPages(),
        updateMangaFromRemote = updateMangaFromRemote,
        trackerManager = manager,
        getManga = mockk { coEvery { await(manga.id) } answers { storedManga } },
        upsertTrack = mockk {
            coEvery { awaitAll(any()) } answers {
                val tracks = firstArg<List<Track>>()
                val trackerIds = tracks.map { it.trackerId }
                savedTracks = savedTracks.filterNot { it.trackerId in trackerIds } + tracks
            }
        },
        deleteTrack = mockk {
            coEvery { await(manga.id, any()) } answers {
                savedTracks = savedTracks.filterNot { it.trackerId == secondArg<Long>() }
            }
        },
    )

    private fun chapters(upTo: Int) = (1..upTo).map {
        Chapter.create().copy(id = it.toLong(), number = "$it", name = "Chapter $it")
    }

    private fun followed(vararg listedWorks: ListedWork) = joinLists(listedWorks.toList()).single()

    private fun answering(vararg listedWorks: ListedWork) {
        listedWorks.forEach { currentTracks[it.track.trackerId] = it.track }
    }

    private fun savedChapters() = savedTracks.associate { it.trackerId to it.lastChapterRead }

    private fun numbers(range: IntRange) = range.map { it.toDouble() }

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
        mockkStatic("eu.kanade.tachiyomi.util.system.ToastExtensionsKt")
        mockkStatic("tachiyomi.core.common.i18n.LocalizeKt")
        every { context.stringResource(MR.strings.added_page_behind, *anyVararg()) } answers {
            notices += secondArgs()
            "notice"
        }
        every { context.toast(any<String>(), any(), any()) } returns mockk<Toast>()
    }

    private fun MockKAnswerScope<String, String>.secondArgs(): List<Any> {
        return (args.last() as Array<*>).filterNotNull()
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
        unmockkAll()
    }

    @Test
    fun `adding tracks the work on both lists as they are and marks up to the furthest`() = runTest {
        val listedWorks = arrayOf(
            aniListWork(1, "The Hero", chapter = 57.0, myAnimeListId = 5),
            myAnimeListWork(5, "The Hero", chapter = 55.0),
        )
        answering(*listedWorks)
        chapters = chapters(upTo = 60)

        addListedWork().link(manga, ListLink(followed(*listedWorks), hasFetchedChapters = true))

        savedChapters() shouldBe mapOf(Anilist.ID to 57.0, MyAnimeList.ID to 55.0)
        savedTracks.map { it.mangaId } shouldBe listOf(1L, 1L)
        markedNumbers shouldBe numbers(1..57)
    }

    @Test
    fun `a dropped private work is saved as it is on the list`() = runTest {
        val listedWork = aniListWork(1, "The Hero", chapter = 57.0, status = Anilist.DROPPED)
        val currentTrack = listedWork.track.copy(score = 80.0, private = true)
        currentTracks[Anilist.ID] = currentTrack
        chapters = chapters(upTo = 60)

        addListedWork().link(manga, ListLink(followed(listedWork), hasFetchedChapters = true))

        savedTracks shouldBe listOf(currentTrack.copy(mangaId = manga.id))
    }

    @Test
    fun `adding with chapters already read writes nothing to the list`() = runTest {
        val listedWork = aniListWork(1, "The Hero", chapter = 57.0, status = Anilist.DROPPED)
        val currentTrack = listedWork.track.copy(score = 80.0, private = true)
        currentTracks[Anilist.ID] = currentTrack
        chapters = chapters(upTo = 60).map { it.copy(read = it.id <= 3) }

        addListedWork().link(manga, ListLink(followed(listedWork), hasFetchedChapters = true))

        savedTracks shouldBe listOf(currentTrack.copy(mangaId = manga.id))
        markedNumbers shouldBe numbers(4..57)
        coVerify(exactly = 0) {
            val _ = aniList.bind(any(), any())
            val _ = aniList.update(any(), any())
            val _ = aniList.refresh(any())
        }
    }

    @Test
    fun `an old track of a list where it's paused is removed and doesn't count`() = runTest {
        val listedWorks = arrayOf(
            aniListWork(1, "The Hero", chapter = 80.0, status = Anilist.ON_HOLD, myAnimeListId = 5),
            myAnimeListWork(5, "The Hero", chapter = 55.0),
        )
        savedTracks = listOf(listedWorks[0].track.copy(mangaId = manga.id, status = Anilist.READING))
        answering(*listedWorks)
        chapters = chapters(upTo = 90)

        addListedWork().link(manga, ListLink(followed(*listedWorks), hasFetchedChapters = true))

        savedChapters() shouldBe mapOf(MyAnimeList.ID to 55.0)
        markedNumbers shouldBe numbers(1..55)
    }

    @Test
    fun `only the old track of a list that no longer has it is removed`() = runTest {
        val listedWork = aniListWork(1, "The Hero", chapter = 57.0)
        savedTracks = listOf(listedWork.track, myAnimeListWork(5, "The Hero", chapter = 20.0).track)
        currentTracks[Anilist.ID] = null
        chapters = chapters(upTo = 60)

        addListedWork().link(manga, ListLink(followed(listedWork), hasFetchedChapters = true))

        savedChapters() shouldBe mapOf(MyAnimeList.ID to 20.0)
    }

    @Test
    fun `your progress is read when adding`() = runTest {
        val listedWork = aniListWork(1, "The Hero", chapter = 57.0)
        answering(aniListWork(1, "The Hero", chapter = 60.0))
        chapters = chapters(upTo = 70)

        addListedWork().link(manga, ListLink(followed(listedWork), hasFetchedChapters = true))

        markedNumbers shouldBe numbers(1..60)
    }

    @Test
    fun `a tracker that doesn't answer counts as last saved`() = runTest {
        chapters = chapters(upTo = 70)
        val work = followed(aniListWork(1, "The Hero", chapter = 57.0))

        addListedWork().link(manga, ListLink(work, hasFetchedChapters = true))

        savedChapters() shouldBe mapOf(Anilist.ID to 57.0)
        markedNumbers shouldBe numbers(1..57)
    }

    @Test
    fun `a list where it's paused is neither tracked nor counted`() = runTest {
        val listedWorks = arrayOf(
            aniListWork(1, "The Hero", chapter = 80.0, status = Anilist.ON_HOLD, myAnimeListId = 5),
            myAnimeListWork(5, "The Hero", chapter = 55.0),
        )
        answering(*listedWorks)
        chapters = chapters(upTo = 90)

        addListedWork().link(manga, ListLink(followed(*listedWorks), hasFetchedChapters = true))

        savedChapters() shouldBe mapOf(MyAnimeList.ID to 55.0)
        markedNumbers shouldBe numbers(1..55)
    }

    @Test
    fun `a work paused or taken off a list since it was saved isn't tracked there`() = runTest {
        val listedWorks = arrayOf(
            aniListWork(1, "The Hero", chapter = 57.0, myAnimeListId = 5),
            myAnimeListWork(5, "The Hero", chapter = 55.0),
        )
        currentTracks[Anilist.ID] = listedWorks[0].track.copy(status = Anilist.ON_HOLD)
        currentTracks[MyAnimeList.ID] = null
        chapters = chapters(upTo = 60)

        addListedWork().link(manga, ListLink(followed(*listedWorks), hasFetchedChapters = true))

        savedTracks shouldBe emptyList()
        markedNumbers shouldBe emptyList()
    }

    @Test
    fun `a page below your progress isn't marked and says how far each goes`() = runTest {
        val listedWork = aniListWork(1, "The Hero", chapter = 57.0)
        answering(listedWork)
        chapters = chapters(upTo = 12)

        addListedWork().link(manga, ListLink(followed(listedWork), hasFetchedChapters = true))

        markedNumbers shouldBe emptyList()
        notices shouldBe listOf(listOf("The Hero", "12", "57"))
    }

    @Test
    fun `a page that didn't answer is marked when its chapters first arrive, even after a restart`() = runTest {
        val listedWork = aniListWork(1, "The Hero", chapter = 57.0)
        answering(listedWork)

        addListedWork().link(manga, ListLink(followed(listedWork), hasFetchedChapters = false))
        savedChapters() shouldBe mapOf(Anilist.ID to 57.0)
        markedNumbers shouldBe emptyList()

        chapters = chapters(upTo = 60)
        val pagesAfterRestart = pendingPages()
        pagesAfterRestart.onChaptersReceived(manga) shouldBe (1L..57L).toSet()
        pagesAfterRestart.onChaptersReceived(manga) shouldBe emptySet()
        pendingPages().onChaptersReceived(manga) shouldBe emptySet()
        markedNumbers shouldBe numbers(1..57)
    }

    @Test
    fun `chapters of an earlier visit don't tell that an unanswering page is behind`() = runTest {
        val listedWork = aniListWork(1, "The Hero", chapter = 57.0)
        answering(listedWork)
        chapters = chapters(upTo = 40)

        addListedWork().link(manga, ListLink(followed(listedWork), hasFetchedChapters = false))
        notices shouldBe emptyList()

        chapters = chapters(upTo = 60)
        pendingPages().onChaptersReceived(manga) shouldBe (1L..57L).toSet()
    }

    @Test
    fun `chapters of a page that wasn't waiting are left alone`() = runTest {
        savedTracks = listOf(aniListWork(1, "The Hero", chapter = 57.0).track)
        chapters = chapters(upTo = 60)

        pendingPages().onChaptersReceived(manga) shouldBe emptySet()
        markedNumbers shouldBe emptyList()
    }

    @Test
    fun `a page taken out of the library while waiting isn't marked`() = runTest {
        val listedWork = aniListWork(1, "The Hero", chapter = 57.0)
        answering(listedWork)
        addListedWork().link(manga, ListLink(followed(listedWork), hasFetchedChapters = false))

        chapters = chapters(upTo = 60)
        pendingPages().onChaptersReceived(manga.copy(favoriteAt = null)) shouldBe emptySet()
        markedNumbers shouldBe emptyList()
    }

    @Test
    fun `only doubtful matches and pages of another work are asked about`() {
        val work = followed(aniListWork(1, "The Hero", authors = listOf("Kim Dan")))
        val addListedWork = addListedWork()
        fun asks(isFirm: Boolean, answeredPage: Manga?) =
            addListedWork.prepare(
                manga,
                TitleMatch.Followed(work, isFirm),
                answeredPage?.let { FetchedPage(it, hasChapters = true) },
            ).needsConfirmation

        asks(isFirm = true, answeredPage = manga.copy(author = "Kim Dan")) shouldBe false
        asks(isFirm = true, answeredPage = manga) shouldBe false
        asks(isFirm = true, answeredPage = null) shouldBe false
        asks(isFirm = true, answeredPage = manga.copy(author = "Someone Else")) shouldBe true
        asks(isFirm = false, answeredPage = manga.copy(author = "Kim Dan")) shouldBe true
        asks(isFirm = false, answeredPage = null) shouldBe true
    }

    @Test
    fun `a page without chapters is compared by its new details and waits for its chapters`() = runTest {
        storedManga = manga.copy(author = "Someone Else")
        answerPage(Result.failure(NoChaptersException()))
        val addListedWork = addListedWork(scope = backgroundScope)
        val work = followed(aniListWork(1, "The Hero", authors = listOf("Kim Dan")))

        val fetchedPage = addListedWork.fetchPage(manga)
        val addition = addListedWork.prepare(manga, TitleMatch.Followed(work, isFirm = true), fetchedPage)

        fetchedPage shouldBe FetchedPage(storedManga, hasChapters = false)
        addition.needsConfirmation shouldBe true
        addition.link.hasFetchedChapters shouldBe false
    }

    @Test
    fun `a page that fails any other way doesn't answer`() = runTest {
        answerPage(Result.failure(IOException("No answer")))

        addListedWork(scope = backgroundScope).fetchPage(manga) shouldBe null
    }

    private fun answerPage(result: Result<RemoteMangaUpdate>) {
        coEvery {
            updateMangaFromRemote(manga, updateDetails = true, updateChapters = true, any(), any())
        } returns result
    }

    @Test
    fun `a page that takes too long counts as not answering but goes on loading`() = runTest {
        val slowAnswer = CompletableDeferred<Result<RemoteMangaUpdate>>()
        coEvery {
            updateMangaFromRemote(manga, updateDetails = true, updateChapters = true, any(), any())
        } coAnswers { slowAnswer.await() }

        addListedWork(scope = backgroundScope).fetchPage(manga) shouldBe null
        slowAnswer.isCancelled shouldBe false
    }

    @Test
    fun `cancelling stops the fetch`() = runTest {
        var isCancelled = false
        coEvery {
            updateMangaFromRemote(manga, updateDetails = true, updateChapters = true, any(), any())
        } coAnswers {
            try {
                awaitCancellation()
            } finally {
                isCancelled = true
            }
        }

        val fetch = async { addListedWork(scope = backgroundScope).fetchPage(manga) }
        testScheduler.advanceTimeBy(1_000)
        fetch.cancel()
        testScheduler.advanceTimeBy(1)

        isCancelled shouldBe true
    }
}
