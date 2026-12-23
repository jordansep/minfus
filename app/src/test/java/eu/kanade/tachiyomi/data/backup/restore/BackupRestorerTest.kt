package eu.kanade.tachiyomi.data.backup.restore

import android.content.Context
import android.graphics.Color
import android.net.Uri
import eu.kanade.tachiyomi.data.backup.BackupDecoder
import eu.kanade.tachiyomi.data.backup.BackupNotifier
import eu.kanade.tachiyomi.data.backup.models.Backup
import eu.kanade.tachiyomi.data.backup.models.BackupManga
import eu.kanade.tachiyomi.data.backup.models.BackupSource
import eu.kanade.tachiyomi.data.backup.models.toBackupWorkLinks
import eu.kanade.tachiyomi.data.backup.restore.restorers.MangaRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.WorkLinksRestorer
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.protobuf.ProtoBuf
import minfus.linked.LinkStore
import minfus.linked.PageRef
import minfus.linked.WorkLinks
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.domain.manga.interactor.GetFavorites
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.source.repository.StubSourceRepository
import tachiyomi.i18n.MR
import java.io.File
import java.io.IOException

class BackupRestorerTest {

    @TempDir
    lateinit var cacheDir: File

    private val firstWork = PageRef(sourceId = 1, url = "/first")
    private val secondWork = PageRef(sourceId = 1, url = "/second")
    private val firstPage = PageRef(sourceId = 2, url = "/first-page")
    private val secondPage = PageRef(sourceId = 2, url = "/second-page")

    private val backupLinks = WorkLinks.EMPTY
        .link(firstPage, "First", firstWork)
        .link(secondPage, "Second", secondWork)
        .refuse(secondPage, firstWork)

    private var phoneLinks = WorkLinks.EMPTY
    private var areLinksWritable = true
    private val library = mutableSetOf<PageRef>()
    private var failingWork: PageRef? = null

    private val linkStore = mockk<LinkStore> {
        coEvery { changeOnceWritten(any()) } coAnswers {
            if (areLinksWritable) phoneLinks = firstArg<(WorkLinks) -> WorkLinks>()(phoneLinks)
            areLinksWritable
        }
    }
    private val getFavorites = mockk<GetFavorites> {
        coEvery { await() } answers { library.map { Manga.create().copy(source = it.sourceId, url = it.url) } }
    }
    private val mangaRestorer = mockk<MangaRestorer> {
        coEvery { restore(any(), any()) } answers {
            val works = firstArg<List<BackupManga>>().map { PageRef(it.source, it.url) }
            if (failingWork in works) throw IOException("Broken entry")
            library += works
        }
    }
    private val stubSourceRepository = mockk<StubSourceRepository>(relaxed = true) {
        coEvery { getStubSource(any()) } returns null
    }
    private val notifier = mockk<BackupNotifier>(relaxed = true)
    private val context = mockk<Context>()

    @BeforeEach
    fun setUp() {
        mockkStatic("tachiyomi.core.common.i18n.LocalizeKt")
        every { context.stringResource(any()) } returns "Text"
        every { context.stringResource(MR.strings.links_restore_failed) } returns LINKS_ERROR
        every { context.externalCacheDir } returns cacheDir
        // ContextExtensions.kt, which creates the error log, builds a color when it loads
        mockkStatic(Color::class)
        every { Color.rgb(any<Int>(), any<Int>(), any<Int>()) } returns 0
    }

    @AfterEach
    fun tearDown() {
        unmockkStatic("tachiyomi.core.common.i18n.LocalizeKt")
        unmockkStatic(Color::class)
    }

    private suspend fun restore(links: WorkLinks?, options: RestoreOptions = RestoreOptions()) {
        val backup = Backup(
            backupManga = listOf(firstWork, secondWork).map { BackupManga(source = it.sourceId, url = it.url) },
            backupSources = listOf(BackupSource("Linked source", sourceId = 2, language = "en")),
            backupWorkLinks = links?.toBackupWorkLinks(),
        )
        val bytes = ProtoBuf.encodeToByteArray(Backup.serializer(), backup)
        val uri = mockk<Uri>()
        every { context.contentResolver } returns mockk {
            every { openInputStream(uri) } answers { bytes.inputStream() }
        }

        BackupRestorer(
            notifier = notifier,
            isSync = false,
            context = context,
            downloadCache = mockk(relaxed = true),
            categoriesRestorer = mockk(relaxed = true),
            preferenceRestorer = mockk(relaxed = true),
            extensionStoreRestorer = mockk(relaxed = true),
            mangaRestorer = mangaRestorer,
            workLinksRestorer = WorkLinksRestorer(linkStore, getFavorites),
            backupDecoder = BackupDecoder(context, ProtoBuf),
            sourceManager = mockk { coEvery { this@mockk.get(any()) } returns null },
            stubSourceRepository = stubSourceRepository,
        ).restore(uri, options)
    }

    private fun verifyErrorCount(count: Int) {
        verify(exactly = 1) { notifier.showRestoreComplete(any(), count, any(), any(), any()) }
    }

    private fun errorLog() = File(cacheDir, "mihon_restore_error.txt").readText()

    @Test
    fun `restoring the library brings its links and the names of their extensions`() = runTest {
        restore(backupLinks)

        phoneLinks shouldBe backupLinks
        coVerify { stubSourceRepository.upsertStubSource(2, "en", "Linked source") }
        verifyErrorCount(0)
    }

    @Test
    fun `links are added against the library as the restore leaves it`() = runTest {
        phoneLinks = WorkLinks.EMPTY.link(firstPage, "First", PageRef(sourceId = 9, url = "/gone"))

        restore(backupLinks)

        phoneLinks.workOf(firstPage) shouldBe firstWork
    }

    @Test
    fun `an entry that fails to restore leaves its links waiting and the others in place`() = runTest {
        failingWork = secondWork

        restore(backupLinks)

        library shouldBe setOf(firstWork)
        phoneLinks shouldBe backupLinks
        verifyErrorCount(1)
    }

    @Test
    fun `a backup without links leaves the phone's as they are`() = runTest {
        val linksBefore = WorkLinks.EMPTY.link(firstPage, "First", secondWork)
        phoneLinks = linksBefore

        restore(links = null)

        library shouldBe setOf(firstWork, secondWork)
        phoneLinks shouldBe linksBefore
        coVerify(exactly = 0) { val _ = linkStore.changeOnceWritten(any()) }
        verifyErrorCount(0)
    }

    @Test
    fun `restoring without the library leaves the phone's links as they are`() = runTest {
        restore(backupLinks, RestoreOptions(libraryEntries = false))

        phoneLinks shouldBe WorkLinks.EMPTY
        coVerify(exactly = 0) { val _ = linkStore.changeOnceWritten(any()) }
    }

    @Test
    fun `links that can't be written are reported and the library is restored`() = runTest {
        val linksBefore = WorkLinks.EMPTY.link(firstPage, "First", secondWork)
        phoneLinks = linksBefore
        areLinksWritable = false

        restore(backupLinks)

        library shouldBe setOf(firstWork, secondWork)
        phoneLinks shouldBe linksBefore
        verifyErrorCount(1)
        errorLog() shouldContain LINKS_ERROR
    }

    @Test
    fun `an unexpected failure adding the links doesn't stop the restore`() = runTest {
        coEvery { getFavorites.await() } throws IllegalStateException("Database closed")

        restore(backupLinks)

        library shouldBe setOf(firstWork, secondWork)
        verifyErrorCount(1)
        errorLog() shouldContain LINKS_ERROR
    }

    private companion object {
        const val LINKS_ERROR = "Couldn't save the linked pages"
    }
}
