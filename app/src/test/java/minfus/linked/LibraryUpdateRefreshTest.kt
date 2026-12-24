package minfus.linked

import android.content.Context
import androidx.work.Data
import androidx.work.ListenableWorker.Result
import androidx.work.WorkerParameters
import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.App
import eu.kanade.tachiyomi.data.library.LibraryUpdateNotifier
import eu.kanade.tachiyomi.data.library.LibraryUpdateWorker
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.util.system.setForegroundSafely
import io.kotest.matchers.shouldBe
import io.mockk.Called
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import io.mockk.verify
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import mihon.app.di.AppGraph
import mihon.domain.chapter.interactor.FilterChaptersForDownload
import mihon.domain.source.interactor.UpdateMangaFromRemote
import mihon.domain.source.models.RemoteMangaUpdate
import minfus.challenge.PendingChallenges
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.manga.interactor.FetchInterval
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.MangaStatus
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.i18n.MR
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class LibraryUpdateRefreshTest {

    private val trackerListStore = mockk<TrackerListStore>()
    private val updateMangaFromRemote = mockk<UpdateMangaFromRemote>()
    private val libraryPreferences = LibraryPreferences(InMemoryPreferenceStore())

    @BeforeEach
    fun setUp() {
        mockkStatic("eu.kanade.tachiyomi.util.system.WorkManagerExtensionsKt")
        coEvery { any<LibraryUpdateWorker>().setForegroundSafely() } returns Unit
        // The reasons for skipping works are logged
        mockkStatic("tachiyomi.core.common.i18n.LocalizeKt")
        every { any<Context>().stringResource(any<StringResource>()) } returns ""
    }

    @AfterEach
    fun tearDown() = unmockkAll()

    private fun libraryWork(status: MangaStatus) = LibraryManga(
        manga = Manga.create().copy(
            id = 1,
            title = "Vagabond",
            status = status,
            favoriteAt = Instant.fromEpochSeconds(1),
        ),
        categories = emptyList(),
        totalChapters = 0,
        readCount = 0,
        bookmarkCount = 0,
        latestUpload = null,
        chapterFetchedAt = null,
        lastRead = null,
    )

    private fun workerFor(library: List<LibraryManga>): LibraryUpdateWorker {
        val dependencies = mapOf(
            "trackerListStore" to trackerListStore,
            "libraryPreferences" to libraryPreferences,
            "getLibraryManga" to mockk<GetLibraryManga> { coEvery { await() } returns library },
            "getManga" to mockk<GetManga> { coEvery { await(1) } returns library.firstOrNull()?.manga },
            "sourceManager" to mockk<SourceManager>(relaxed = true),
            "updateMangaFromRemote" to updateMangaFromRemote,
            "filterChaptersForDownload" to mockk<FilterChaptersForDownload> {
                coEvery { await(any(), any()) } returns emptyList()
            },
            "linkedChapters" to mockk<LinkedChapters> { coEvery { linkedPagesToUpdate(any()) } returns emptyList() },
            "fetchInterval" to FetchInterval(mockk()),
            "notifier" to mockk<LibraryUpdateNotifier>(relaxed = true),
            "pendingChallenges" to PendingChallenges(InMemoryPreferenceStore(), Json),
        )
        val graph = mockk<AppGraph>()
        every { graph.inject(any<LibraryUpdateWorker>()) } answers {
            val worker = firstArg<LibraryUpdateWorker>()
            dependencies.forEach { (name, dependency) ->
                val field = LibraryUpdateWorker::class.java.getDeclaredField(name)
                field.isAccessible = true
                field.set(worker, dependency)
            }
        }
        val app = mockk<App> { every { this@mockk.graph } returns graph }
        val context = mockk<Context> { every { applicationContext } returns app }
        // Without a category, so the update covers the whole library
        val parameters = mockk<WorkerParameters>(relaxed = true) { every { inputData } returns Data.EMPTY }
        return LibraryUpdateWorker(context, parameters)
    }

    @Test
    fun `updating the library refreshes the lists even when it skips every work`() = runTest {
        coEvery { trackerListStore.refresh() } returns Unit

        workerFor(listOf(libraryWork(MangaStatus.Completed))).doWork() shouldBe Result.success()

        coVerify(exactly = 1) { trackerListStore.refresh() }
        verify(exactly = 1) { val _ = any<Context>().stringResource(MR.strings.skipped_reason_completed) }
        verify { updateMangaFromRemote wasNot Called }
    }

    @Test
    fun `chapters arrive and the update ends though the trackers never answer`() = runBlocking<Unit> {
        coEvery { trackerListStore.refresh() } coAnswers { awaitCancellation() }
        val work = libraryWork(MangaStatus.Ongoing)
        coEvery { updateMangaFromRemote(any<Source>(), any(), any(), any(), any(), any()) } returns
            kotlin.Result.success(RemoteMangaUpdate(work.manga, listOf(Chapter.create())))
        val newUpdatesCount = libraryPreferences.newUpdatesCount

        // The timeout runs on this clock, which stands still until it's moved
        val clock = TestCoroutineScheduler()
        // Apart, since a failed check would otherwise wait for an update that needs the clock to end
        val update = CoroutineScope(StandardTestDispatcher(clock)).async { workerFor(listOf(work)).doWork() }
        clock.runCurrent()
        withTimeout(5.seconds) {
            val _ = newUpdatesCount.changes().first { it == 1 }
        }
        update.isCompleted shouldBe false

        clock.advanceTimeBy(1.minutes)
        withTimeout(5.seconds) {
            while (!update.isCompleted) {
                clock.runCurrent()
                delay(10.milliseconds)
            }
        }
        update.await() shouldBe Result.success()
    }
}
