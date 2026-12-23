package minfus.linked

import dev.zacsweers.metro.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.source.service.SourceManager

/** The same chapter on another page of its work, on the source [sourceName]. */
data class ChapterElsewhere(val chapter: Chapter, val sourceName: String)

/** Finds where else to read a chapter that doesn't open: your page of the work or another page linked to it. */
@Inject
class FindChapterElsewhere(
    private val linkStore: LinkStore,
    private val getManga: GetManga,
    private val getChaptersByMangaId: GetChaptersByMangaId,
    private val sourceManager: SourceManager,
) {

    suspend fun await(manga: Manga, chapterId: Long): ChapterElsewhere? {
        return try {
            find(manga, chapterId)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            logcat(LogPriority.WARN, e) { "Couldn't look for the chapter on the linked pages" }
            null
        }
    }

    private suspend fun find(manga: Manga, chapterId: Long): ChapterElsewhere? {
        val chapter = getChaptersByMangaId.await(manga.id).find { it.id == chapterId } ?: return null
        return otherPagesOf(linkStore.awaitLinks(), manga.toPageRef(), manga.favorite).firstNotNullOfOrNull { page ->
            val source = sourceManager.get(page.sourceId) ?: return@firstNotNullOfOrNull null
            val pageManga = getManga.subscribe(page.url, page.sourceId).first()
                ?: return@firstNotNullOfOrNull null
            val pageChapters = getChaptersByMangaId.await(pageManga.id, applyScanlatorFilter = true)
            sameChapter(chapter, pageChapters)?.let { ChapterElsewhere(it, source.name) }
        }
    }
}

/**
 * The other pages of the work [page] belongs to, your page first, on other sources than its own and leaving out those
 * whose last update failed. None when [page] is neither linked nor your page of the work.
 */
fun otherPagesOf(links: WorkLinks, page: PageRef, isYourPage: Boolean): List<PageRef> {
    val work = if (isYourPage) page else links.workOf(page) ?: return emptyList()
    val workPages = listOf(work) + links.pagesOf(work).map { it.page }
    return workPages.filter { it.sourceId != page.sourceId && it !in links.failing }
}

/** The chapter of [pageChapters] with the number of [chapter], or null when either has none. */
fun sameChapter(chapter: Chapter, pageChapters: List<Chapter>): Chapter? {
    if (!chapter.isRecognizedNumber) return null
    return pageChapters.find { it.isRecognizedNumber && it.chapterNumber == chapter.chapterNumber }
}
