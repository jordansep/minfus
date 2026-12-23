package eu.kanade.tachiyomi.data.backup.create

import android.net.Uri
import com.hippo.unifile.UniFile
import eu.kanade.tachiyomi.data.backup.BackupReader
import eu.kanade.tachiyomi.data.backup.create.creators.SourcesBackupCreator
import eu.kanade.tachiyomi.data.backup.create.creators.WorkLinksBackupCreator
import eu.kanade.tachiyomi.data.backup.models.Backup
import eu.kanade.tachiyomi.data.backup.models.BackupExtensionStore
import eu.kanade.tachiyomi.data.backup.models.BackupManga
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.protobuf.ProtoBuf
import minfus.linked.LinkStore
import minfus.linked.PageRef
import minfus.linked.WorkLinks
import okio.Buffer
import okio.GzipSource
import okio.buffer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tachiyomi.domain.source.model.StubSource
import java.io.ByteArrayOutputStream

class BackupCreatorTest {

    private val work = PageRef(sourceId = 1, url = "/work")
    private val linkedPage = PageRef(sourceId = 2, url = "/linked")
    private val refusedPage = PageRef(sourceId = 3, url = "/refused")

    private var phoneLinks = WorkLinks.EMPTY
        .link(linkedPage, "Linked", work)
        .refuse(refusedPage, work)

    private val linkStore = mockk<LinkStore> {
        // Nothing has read the links file yet, as in a worker started without the app's UI
        every { links } returns MutableStateFlow(null)
        coEvery { awaitLinks() } answers { phoneLinks }
    }

    private val output = ByteArrayOutputStream()
    private val fileUri = mockk<Uri>()
    private val folderUri = mockk<Uri>()

    @BeforeEach
    fun setUp() {
        val file = mockk<UniFile> {
            every { isFile } returns true
            every { openOutputStream() } returns output
            every { getUri() } returns fileUri
            every { delete() } returns true
        }
        val folder = mockk<UniFile> {
            every { isFile } returns false
            every { listFiles(any()) } returns emptyArray()
            every { createFile(any()) } returns file
        }
        mockkStatic(UniFile::class)
        every { UniFile.fromUri(any(), fileUri) } returns file
        every { UniFile.fromUri(any(), folderUri) } returns folder
    }

    @AfterEach
    fun tearDown() {
        unmockkStatic(UniFile::class)
    }

    // Keeps a backup without the library from being empty, which is an error
    private val store = BackupExtensionStore(
        indexUrl = "https://example.org/index.min.json",
        name = "Store",
        badgeLabel = null,
        signingKey = "key",
        contactWebsite = "https://example.org",
        contactDiscord = null,
        isLegacy = false,
        extensionListUrl = null,
        iconUrl = null,
    )

    private suspend fun backup(options: BackupOptions, isAutoBackup: Boolean = false): Backup {
        val creator = BackupCreator(
            isAutoBackup = isAutoBackup,
            context = mockk(),
            parser = ProtoBuf,
            getFavorites = mockk { coEvery { await() } returns emptyList() },
            backupPreferences = mockk(relaxed = true),
            mangaRepository = mockk { coEvery { getReadMangaNotInLibrary() } returns emptyList() },
            categoriesBackupCreator = mockk { coEvery { this@mockk.invoke() } returns emptyList() },
            mangaBackupCreator = mockk {
                every { this@mockk.invoke(any(), any()) } returns
                    flowOf(BackupManga(source = work.sourceId, url = work.url, title = "Work"))
            },
            preferenceBackupCreator = mockk {
                every { createApp(any()) } returns emptyList()
                coEvery { createSource(any()) } returns emptyList()
            },
            extensionStoresBackupCreator = mockk { coEvery { this@mockk.invoke() } returns listOf(store) },
            sourcesBackupCreator = SourcesBackupCreator(
                mockk {
                    coEvery { getOrStub(any()) } answers {
                        StubSource(id = firstArg(), language = "en", name = "Source ${firstArg<Long>()}")
                    }
                },
            ),
            workLinksBackupCreator = WorkLinksBackupCreator(linkStore),
            backupFileValidator = mockk { coEvery { validate(any()) } returns mockk() },
        )
        val _ = creator.backup(if (isAutoBackup) folderUri else fileUri, options)

        val source = Buffer().write(output.toByteArray())
        return BackupReader(GzipSource(source).buffer(), ProtoBuf).readMetadata()
    }

    @Test
    fun `a backup with the library carries the linked and refused pages`() = runTest {
        backup(BackupOptions()).backupWorkLinks?.toWorkLinks() shouldBe phoneLinks
    }

    @Test
    fun `an automatic backup carries the same links`() = runTest {
        backup(BackupOptions(), isAutoBackup = true).backupWorkLinks?.toWorkLinks() shouldBe phoneLinks
    }

    @Test
    fun `a backup names the extensions of the linked pages`() = runTest {
        val sourceNames = backup(BackupOptions()).backupSources.map { it.name }

        sourceNames shouldContainExactlyInAnyOrder listOf("Source 1", "Source 2")
    }

    @Test
    fun `a backup without the library carries no links or their extensions`() = runTest {
        val backup = backup(BackupOptions(libraryEntries = false))

        backup.backupWorkLinks.shouldBeNull()
        backup.backupSources shouldBe emptyList()
    }

    @Test
    fun `a backup without links leaves the field out`() = runTest {
        phoneLinks = WorkLinks.EMPTY

        backup(BackupOptions()).backupWorkLinks.shouldBeNull()
    }
}
