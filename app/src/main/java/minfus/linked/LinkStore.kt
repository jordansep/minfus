package minfus.linked

import android.content.Context
import android.util.AtomicFile
import androidx.core.util.readText
import androidx.core.util.writeText
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.source.getNameForMangaInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import logcat.LogPriority
import mihon.core.metro.AppCoroutineScope
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.manga.interactor.NetworkToLocalManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.source.service.SourceManager
import java.io.File
import java.io.IOException

/** Keeps the links between pages and library works, and the pages refused for them, on the phone. */
@Inject
@SingleIn(AppScope::class)
class LinkStore(
    context: Context,
    @AppCoroutineScope private val scope: CoroutineScope,
    private val titleIndex: TitleIndex,
    private val getManga: GetManga,
    private val networkToLocalManga: NetworkToLocalManga,
    private val sourceManager: SourceManager,
    private val sourcePreferences: SourcePreferences,
    private val json: Json,
) {

    /** Null until the file has been read: until then nothing can tell a refused page from a new one. */
    val links: StateFlow<WorkLinks?>
        field = MutableStateFlow<WorkLinks?>(null)

    /** The database ids of the linked pages whose work is in the library. */
    val linkedMangaIds: StateFlow<Set<Long>> = links
        .filterNotNull()
        .combine(titleIndex.matcher, ::linkedPagesInLibrary)
        .distinctUntilChanged()
        .flatMapLatest { linkedPages ->
            // combine() over no flows never emits
            if (linkedPages.isEmpty()) return@flatMapLatest flowOf(emptySet())
            val pageRows = linkedPages.map { getManga.subscribe(it.page.url, it.page.sourceId) }
            combine(pageRows) { mangas -> mangas.mapNotNullTo(mutableSetOf()) { it?.id } }
        }
        // Eagerly, so History doesn't show the add button on linked pages while the ids are looked up again
        .stateIn(scope, SharingStarted.Eagerly, emptySet())

    // A Minfus file rather than a table, so Mihon's database schema and migrations stay untouched
    private val file = AtomicFile(File(context.filesDir, "minfus/links.json"))

    // Changes wait for the file to be read, so an early one can't be overwritten by it or skip a refusal in it
    private val fileMutex = Mutex()

    /** Reads the links at launch, so the first pages browsed already show them. Once they're read, calls do nothing. */
    fun start() {
        scope.launch(Dispatchers.IO) {
            fileMutex.withLock {
                if (links.value == null) links.value = read()
            }
        }
    }

    /** The links, reading the file first when nothing has yet, such as in a worker started before the app's UI. */
    suspend fun awaitLinks(): WorkLinks {
        links.value?.let { return it }
        return withContext(Dispatchers.IO) { fileMutex.withLock { loadedLinks() } }
    }

    fun link(page: PageRef, title: String, work: PageRef) = change { it.link(page, title, work) }

    fun unlink(page: PageRef, work: PageRef) = change { it.unlink(page, work) }

    fun refuse(page: PageRef, work: PageRef) = change { it.refuse(page, work) }

    fun refuseEachOther(works: List<PageRef>) = change { it.refuseEachOther(works) }

    fun recordUpdate(page: PageRef, succeeded: Boolean) = change { it.recordUpdate(page, succeeded) }

    /** The library work [manga] is linked to, if any. */
    fun linkedWork(manga: Manga): TitleEntry? {
        val workLinks = links.value ?: return null
        return linkedWorkOf(titleIndex.matcher.value, workLinks, manga.toPageRef())
    }

    /** The id of the library work [page] is linked to, as links and the library change; null while links are unread. */
    fun linkedWorkId(page: PageRef): Flow<Long?> = links
        .combine(titleIndex.matcher) { workLinks, matcher ->
            workLinks?.let { linkedWorkOf(matcher, it, page)?.mangaId }
        }
        .distinctUntilChanged()

    /** The database id of [linkedPage]'s row, recreating the row if it was cleared. */
    suspend fun localMangaId(linkedPage: LinkedPage): Long = withContext(Dispatchers.IO) {
        val page = linkedPage.page
        val existingManga = getManga.subscribe(page.url, page.sourceId).first()
        if (existingManga != null) return@withContext existingManga.id

        // Only a missing row is inserted: inserting over an existing one would overwrite some of its details
        val clearedManga = Manga.create().copy(url = page.url, title = linkedPage.title, source = page.sourceId)
        networkToLocalManga(clearedManga).id
    }

    suspend fun sourceName(sourceId: Long): String {
        return sourceManager.getOrStub(sourceId).getNameForMangaInfo(sourcePreferences)
    }

    /** Changes the links only if they reach the file, and returns whether they did. */
    suspend fun changeOnceWritten(transform: (WorkLinks) -> WorkLinks): Boolean = withContext(Dispatchers.IO) {
        fileMutex.withLock {
            val changedLinks = transform(loadedLinks())
            val isWritten = write(changedLinks)
            if (isWritten) links.value = changedLinks
            isWritten
        }
    }

    private fun change(transform: (WorkLinks) -> WorkLinks) {
        scope.launch(Dispatchers.IO) {
            fileMutex.withLock {
                val currentLinks = loadedLinks()
                val changedLinks = transform(currentLinks)
                // Every update of a linked page records its result, which rarely changes anything
                if (changedLinks == currentLinks) return@withLock
                links.value = changedLinks
                val _ = write(changedLinks)
            }
        }
    }

    /** Only called under [fileMutex]. */
    private fun loadedLinks(): WorkLinks {
        return links.value ?: read().also { links.value = it }
    }

    private fun read(): WorkLinks {
        if (!file.baseFile.exists()) return WorkLinks.EMPTY
        return try {
            json.decodeFromString(file.readText())
        } catch (e: Exception) {
            logcat(LogPriority.WARN, e) { "Couldn't read the work links" }
            WorkLinks.EMPTY
        }
    }

    private fun write(workLinks: WorkLinks): Boolean {
        return try {
            file.baseFile.parentFile?.mkdirs()
            file.writeText(json.encodeToString(workLinks))
            true
        } catch (e: IOException) {
            logcat(LogPriority.WARN, e) { "Couldn't write the work links" }
            false
        }
    }
}
