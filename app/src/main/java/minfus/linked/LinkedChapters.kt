package minfus.linked

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.domain.base.BasePreferences
import eu.kanade.domain.chapter.model.applyFilters
import eu.kanade.tachiyomi.data.download.DownloadCache
import eu.kanade.tachiyomi.data.download.DownloadManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.manga.interactor.GetMangaWithChapters
import tachiyomi.domain.manga.model.Manga

/**
 * The chapters of a library work's linked pages: which pages the library update fetches, how many chapters each has
 * beyond your page, and the chapter "continue reading" opens when a linked page goes further than yours.
 */
@Inject
@SingleIn(AppScope::class)
class LinkedChapters(
    private val linkStore: LinkStore,
    private val titleIndex: TitleIndex,
    private val linkedReading: LinkedReading,
    private val getManga: GetManga,
    private val getMangaWithChapters: GetMangaWithChapters,
    private val basePreferences: BasePreferences,
    private val downloadManager: DownloadManager,
    private val downloadCache: DownloadCache,
) {

    /** The rows of [work]'s linked pages to fetch, recreating cleared ones; a page saved in the library is skipped. */
    suspend fun linkedPagesToUpdate(work: Manga): List<Manga> {
        return linkStore.awaitLinks()
            .pagesOf(work.toPageRef())
            .mapNotNull { linkedPage ->
                val page = getManga.await(linkStore.localMangaId(linkedPage))
                page?.takeUnless { it.favorite }
            }
    }

    /** How many chapters each linked page of the work [workId] has above your page's highest. */
    fun extraChapters(workId: Long): Flow<Map<PageRef, Int>> {
        return workWithLinkedPages(workId)
            .map { linkedWork ->
                linkedWork.pages.associate { (page, pageChapters) ->
                    page.toPageRef() to extraChapters(linkedWork.chapters, pageChapters)
                }
            }
            .distinctUntilChanged()
    }

    /** The chapter continue reading opens on a linked page of the library work [workId]; null when your page wins. */
    fun chapterAhead(workId: Long): Flow<Chapter?> {
        return combine(
            workWithLinkedPages(workId),
            linkedReading.savedProgress(workId),
            basePreferences.downloadedOnly.changes(),
            // Only a trigger: the download state is read through applyFilters
            downloadCache.changes,
        ) { linkedWork, progress, downloadedOnly, _ -> nextLinkedChapter(linkedWork, progress, downloadedOnly) }
            .distinctUntilChanged()
            .flowOn(Dispatchers.IO)
    }

    suspend fun chapterAhead(work: Manga): Chapter? {
        // Reads the links file now if it's still unread, rather than waiting for the app to read it
        val _ = linkStore.awaitLinks()
        return chapterAhead(work.id).first()
    }

    /** [chapterAhead] of every library work with linked pages, by work id, leaving out those where your page wins. */
    fun chaptersAhead(): Flow<Map<Long, Chapter>> {
        return combine(linkStore.links.filterNotNull(), titleIndex.matcher) { links, matcher ->
            linkedPagesInLibrary(links, matcher).mapNotNull { matcher.entry(it.work)?.mangaId }.distinct()
        }
            .distinctUntilChanged()
            .flatMapLatest { workIds ->
                // combine() over no flows never emits
                if (workIds.isEmpty()) return@flatMapLatest flowOf(emptyMap())
                val chaptersByWork = workIds.map { workId -> chapterAhead(workId).map { workId to it } }
                combine(chaptersByWork) { chapters ->
                    chapters.mapNotNull { (workId, chapter) -> chapter?.let { workId to it } }.toMap()
                }
            }
    }

    private fun nextLinkedChapter(linkedWork: LinkedWork, progress: Double?, downloadedOnly: Boolean): Chapter? {
        if (!linkedWork.work.favorite) return null
        // A page whose last update failed would likely fail to open too, and its chapters may be stale
        val workingPages = linkedWork.pages.filterNot { (page, _) -> page.toPageRef() in linkedWork.failingPages }
        // Each page is its own key, so the chosen one comes back with its chapters
        val pagesByThemselves = workingPages.map { pageWithChapters -> pageWithChapters to pageWithChapters.second }
        val (page, pageChapters) = furthestLinkedPage(progress, linkedWork.chapters, pagesByThemselves) ?: return null
        // The page's own chapter filters and offline mode apply, as Mihon's button applies yours
        return nextChapterAfter(progress, pageChapters.applyFilters(page, downloadedOnly, downloadManager))
    }

    private fun workWithLinkedPages(workId: Long): Flow<LinkedWork> {
        val workWithChapters = flow { emitAll(getMangaWithChapters.subscribe(workId)) }
        // Not from workWithChapters: collecting it twice would read every chapter of the work twice
        val workPage = getManga.subscribe(workId).map { it.toPageRef() }.distinctUntilChanged()
        val linkedPages = combine(linkStore.links.filterNotNull(), workPage) { links, page ->
            links.pagesOf(page).map { it.page }
        }
            .distinctUntilChanged()
            .flatMapLatest { pages ->
                if (pages.isEmpty()) return@flatMapLatest flowOf(emptyList())
                combine(pages.map(::pageWithChapters)) { it.filterNotNull() }
            }
        val failingPages = linkStore.links.filterNotNull().map { it.failing }.distinctUntilChanged()
        return combine(workWithChapters, linkedPages, failingPages) { (work, chapters), pages, failing ->
            LinkedWork(work, chapters, pages, failing)
        }
    }

    /** A linked page's row and chapters, or null while it has no row or is saved in the library itself. */
    private fun pageWithChapters(page: PageRef): Flow<Pair<Manga, List<Chapter>>?> {
        return getManga.subscribe(page.url, page.sourceId)
            .map { manga -> manga?.takeUnless { it.favorite }?.id }
            .distinctUntilChanged()
            .flatMapLatest { pageId ->
                if (pageId == null) return@flatMapLatest flowOf(null)
                flow { emitAll(getMangaWithChapters.subscribe(pageId, applyScanlatorFilter = true)) }
            }
    }

    private class LinkedWork(
        val work: Manga,
        val chapters: List<Chapter>,
        val pages: List<Pair<Manga, List<Chapter>>>,
        val failingPages: Set<PageRef>,
    )
}
