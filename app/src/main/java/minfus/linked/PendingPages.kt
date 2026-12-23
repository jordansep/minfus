package minfus.linked

import android.content.Context
import android.widget.Toast
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.presentation.util.formatChapterNumber
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.SetSerializer
import kotlinx.serialization.json.Json
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.domain.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.chapter.interactor.UpdateChapter
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.track.interactor.GetTracks
import tachiyomi.i18n.MR
import java.io.File

/**
 * Marks the pages added from your lists read up to your progress. One that didn't answer when it was added waits in a
 * file for its chapters, however long they take.
 */
@Inject
@SingleIn(AppScope::class)
class PendingPages(
    private val context: Context,
    private val trackerManager: TrackerManager,
    private val getTracks: GetTracks,
    private val getChaptersByMangaId: GetChaptersByMangaId,
    private val updateChapter: UpdateChapter,
    json: Json,
) {

    private val file = JsonFile(
        file = File(context.filesDir, "minfus/pending_pages.json"),
        serializer = SetSerializer(PageRef.serializer()),
        json = json,
    )

    // Held while marking too, so chapters arriving as the page is added are marked once
    private val mutex = Mutex()

    // Null until the file is read. Only touched under the mutex
    private var pages: Set<PageRef>? = null

    /** Marks [manga], just added with its tracks, or leaves it waiting if its page didn't give its chapters. */
    suspend fun onAdded(manga: Manga, hasFetchedChapters: Boolean) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val progress = trackedProgress(manga) ?: return@withContext
            val chapters = getChaptersByMangaId.await(manga.id)
            val outcome = openingOutcome(progress, chapters)
            // Chapters from an earlier visit are enough if they reach your progress, but can't tell the page is behind
            val isWaiting = chapters.isEmpty() || (!hasFetchedChapters && outcome is OpeningOutcome.PageBehind)
            if (isWaiting) {
                save(pendingPages() + manga.toPageRef())
            } else {
                val _ = apply(manga, outcome)
            }
        }
    }

    /** Marks [manga] if it was waiting for the chapters it just received, and returns the ids of those marked. */
    suspend fun onChaptersReceived(manga: Manga): Set<Long> = withContext(Dispatchers.IO) {
        mutex.withLock {
            val page = manga.toPageRef()
            if (page !in pendingPages()) return@withContext emptySet()
            save(pendingPages() - page)
            if (!manga.favorite) return@withContext emptySet()

            apply(manga, openingOutcome(trackedProgress(manga), getChaptersByMangaId.await(manga.id)))
        }
    }

    private suspend fun trackedProgress(manga: Manga): Double? {
        val trackerIds = setOf(trackerManager.aniList.id, trackerManager.myAnimeList.id)
        return furthestChapter(
            getTracks.await(manga.id)
                .filter { it.trackerId in trackerIds }
                .map { it.lastChapterRead },
        )
    }

    private suspend fun apply(manga: Manga, outcome: OpeningOutcome): Set<Long> {
        return when (outcome) {
            OpeningOutcome.Nothing -> emptySet()
            is OpeningOutcome.Mark -> {
                updateChapter.markRead(outcome.chapters)
                outcome.chapters.map { it.id }.toSet()
            }
            is OpeningOutcome.PageBehind -> {
                showPageBehind(manga, outcome)
                emptySet()
            }
        }
    }

    // A toast, since the screen it was added from may be gone by now, or the library may be updating
    private suspend fun showPageBehind(manga: Manga, outcome: OpeningOutcome.PageBehind) {
        val message = context.stringResource(
            MR.strings.added_page_behind,
            manga.title,
            formatChapterNumber(outcome.pageMax),
            formatChapterNumber(outcome.progress),
        )
        withContext(Dispatchers.Main) { context.toast(message, Toast.LENGTH_LONG) }
    }

    private fun pendingPages(): Set<PageRef> {
        return pages ?: file.read().orEmpty().also { pages = it }
    }

    private fun save(changedPages: Set<PageRef>) {
        pages = changedPages
        file.write(changedPages)
    }
}
