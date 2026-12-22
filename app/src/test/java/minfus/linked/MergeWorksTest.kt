package minfus.linked

import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.chapter.model.ChapterUpdate
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.MangaUpdate
import tachiyomi.domain.track.model.Track
import java.io.IOException
import kotlin.time.Instant

/** Merges over an in-memory library, so what a merge and its undo leave behind can be compared whole. */
class MergeWorksTest {

    private data class Library(
        val mangas: Map<Long, Manga>,
        val categories: Map<Long, Set<Long>>,
        val chapters: Map<Long, Chapter>,
        val tracks: Set<Track>,
        val links: WorkLinks,
    )

    private var library = Library(
        mangas = listOf(
            entry(KEPT, notes = "Kept notes"),
            entry(OTHER, notes = "Other notes"),
            entry(THIRD, notes = ""),
        ).associateBy { it.id },
        categories = mapOf(KEPT to setOf(1L, 2L), OTHER to setOf(2L, 3L), THIRD to emptySet()),
        chapters = (chapters(KEPT, upTo = 60, readUpTo = 40) + chapters(OTHER, upTo = 63, readUpTo = 57))
            .associateBy { it.id },
        tracks = emptySet(),
        links = WorkLinks.EMPTY,
    )

    private var areLinksWritable = true
    private var failingStep: Step? = null

    /** Holds the merge at its first write until completed. */
    private var gate: CompletableDeferred<Unit>? = null

    private enum class Step { Categories, Notes, Chapters, Tracks, Library }

    private fun failAt(step: Step) {
        if (failingStep != step) return
        // Only once, as the merge puts back what changed through the same calls
        failingStep = null
        throw IOException("Failed at $step")
    }

    private fun mergeWorks(scope: TestScope) = MergeWorks(
        scope = scope.backgroundScope,
        linkStore = mockk {
            coEvery { awaitLinks() } answers { library.links }
            coEvery { changeOnceWritten(any()) } coAnswers {
                gate?.await()
                if (areLinksWritable) {
                    library = library.copy(links = firstArg<(WorkLinks) -> WorkLinks>()(library.links))
                }
                areLinksWritable
            }
        },
        getCategories = mockk {
            coEvery { await(any()) } answers {
                val categoryIds = library.categories.getValue(firstArg()).ifEmpty { setOf(Category.UNCATEGORIZED_ID) }
                categoryIds.map { Category(id = it, name = "$it", order = it, flags = 0) }
            }
        },
        mangaRepository = mockk {
            coEvery { getMangaById(any()) } answers { library.mangas.getValue(firstArg()) }
            coEvery { setMangaCategories(any(), any()) } answers {
                failAt(Step.Categories)
                library = library.copy(
                    categories = library.categories + (firstArg<Long>() to secondArg<List<Long>>().toSet()),
                )
            }
            coEvery { update(any()) } answers { updateMangas(listOf(firstArg()), Step.Notes) }
            coEvery { updateAll(any()) } answers { updateMangas(firstArg(), Step.Library) }
        },
        chapterRepository = mockk {
            coEvery { getChaptersByMangaIds(any()) } answers {
                library.chapters.values.filter { it.mangaId in firstArg<List<Long>>() }.groupBy { it.mangaId }
            }
            coEvery { updateAll(any()) } answers {
                failAt(Step.Chapters)
                firstArg<List<ChapterUpdate>>().forEach { update ->
                    val chapter = library.chapters.getValue(update.id)
                    val updatedChapter = chapter.copy(
                        read = update.read ?: chapter.read,
                        bookmark = update.bookmark ?: chapter.bookmark,
                    )
                    library = library.copy(chapters = library.chapters + (chapter.id to updatedChapter))
                }
            }
        },
        trackRepository = mockk {
            coEvery { getTracksByMangaIds(any()) } answers {
                library.tracks.filter { it.mangaId in firstArg<List<Long>>() }.groupBy { it.mangaId }
            }
            coEvery { upsertAll(any()) } answers {
                failAt(Step.Tracks)
                firstArg<List<Track>>().forEach { track ->
                    val otherTracks = library.tracks
                        .filterNot { it.mangaId == track.mangaId && it.trackerId == track.trackerId }
                    library = library.copy(tracks = otherTracks.toSet() + track)
                }
            }
            coEvery { delete(any(), any()) } answers {
                val remainingTracks = library.tracks
                    .filterNot { it.mangaId == firstArg<Long>() && it.trackerId == secondArg<Long>() }
                library = library.copy(tracks = remainingTracks.toSet())
            }
        },
        trackerManager = mockk {
            every { aniList } returns mockk { every { id } returns ANILIST_ID }
            every { myAnimeList } returns mockk { every { id } returns MYANIMELIST_ID }
        },
    )

    /** Mirrors the real repository, which answers false rather than throwing. */
    private fun updateMangas(updates: List<MangaUpdate>, step: Step): Boolean {
        if (failingStep == step) {
            failingStep = null
            return false
        }
        updates.forEach { update ->
            val manga = library.mangas.getValue(update.id)
            val updatedManga = manga.copy(
                favoriteAt = if (update.isSet(update::favoriteAt)) update.favoriteAt else manga.favoriteAt,
                notes = update.notes ?: manga.notes,
            )
            library = library.copy(mangas = library.mangas + (manga.id to updatedManga))
        }
        return true
    }

    private fun entry(id: Long, notes: String) = Manga.create().copy(
        id = id,
        source = id,
        url = "/$id",
        title = "Work $id",
        favoriteAt = Instant.fromEpochSeconds(id),
        coverLastModified = Instant.fromEpochSeconds(100 + id),
        viewerFlags = id,
        notes = notes,
    )

    private fun page(id: Long) = PageRef(sourceId = id, url = "/$id")

    private fun chapters(mangaId: Long, upTo: Int, readUpTo: Int) = (1..upTo).map { number ->
        Chapter.create().copy(
            id = mangaId * 1000 + number,
            mangaId = mangaId,
            number = "$number",
            name = "Chapter $number",
            read = number <= readUpTo,
        )
    }

    private fun track(mangaId: Long, trackerId: Long, chapter: Double) = Track(
        id = mangaId * 10 + trackerId,
        mangaId = mangaId,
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

    private fun setChapters(vararg chapters: List<Chapter>) {
        library = library.copy(chapters = chapters.toList().flatten().associateBy { it.id })
    }

    private fun bookmark(mangaId: Long, number: Int) {
        val chapter = library.chapters.getValue(mangaId * 1000 + number)
        library = library.copy(chapters = library.chapters + (chapter.id to chapter.copy(bookmark = true)))
    }

    private fun chapterNumbers(mangaId: Long, predicate: (Chapter) -> Boolean) = library.chapters.values
        .filter { it.mangaId == mangaId && predicate(it) }
        .map { it.chapterNumber.toInt() }

    private fun libraryIds() = library.mangas.values.filter { it.favorite }.map { it.id }

    @Test
    fun `merging leaves one entry with the other pages linked`() = runTest {
        library = library.copy(links = WorkLinks.EMPTY.link(page(EXTRA), "Extra", page(OTHER)))

        mergeWorks(this).merge(KEPT, listOf(OTHER, THIRD), leftOutPages = emptyList()).shouldNotBeNull()

        libraryIds() shouldBe listOf(KEPT)
        library.links.pagesOf(page(KEPT)).map { it.page }.toSet() shouldBe setOf(page(OTHER), page(THIRD), page(EXTRA))
    }

    @Test
    fun `merging joins categories and notes and keeps the entry's cover, date and reading settings`() = runTest {
        val keptBefore = library.mangas.getValue(KEPT)

        mergeWorks(this).merge(KEPT, listOf(OTHER, THIRD), leftOutPages = emptyList()).shouldNotBeNull()

        library.categories.getValue(KEPT) shouldBe setOf(1L, 2L, 3L)
        library.mangas.getValue(KEPT) shouldBe keptBefore.copy(notes = "Kept notes\n\nOther notes")
    }

    @Test
    fun `equal and empty notes stay once`() = runTest {
        library = library.copy(
            mangas = listOf(entry(KEPT, "Same"), entry(OTHER, "Same\n"), entry(THIRD, "")).associateBy { it.id },
        )

        mergeWorks(this).merge(KEPT, listOf(OTHER, THIRD), leftOutPages = emptyList()).shouldNotBeNull()

        library.mangas.getValue(KEPT).notes shouldBe "Same"
    }

    @Test
    fun `the kept entry is read up to your progress and takes the tracker only the other had`() = runTest {
        library = library.copy(tracks = setOf(track(OTHER, MYANIMELIST_ID, 55.0)))

        mergeWorks(this).merge(KEPT, listOf(OTHER), leftOutPages = emptyList()).shouldNotBeNull()

        chapterNumbers(KEPT) { it.read } shouldBe (1..57).toList()
        library.tracks.map { Triple(it.mangaId, it.trackerId, it.lastChapterRead) } shouldBe
            listOf(Triple(KEPT, MYANIMELIST_ID, 55.0))
    }

    @Test
    fun `a tracker both had keeps its furthest chapter`() = runTest {
        library = library.copy(
            tracks = setOf(track(KEPT, ANILIST_ID, 40.0), track(OTHER, ANILIST_ID, 59.0)),
        )

        mergeWorks(this).merge(KEPT, listOf(OTHER), leftOutPages = emptyList()).shouldNotBeNull()

        chapterNumbers(KEPT) { it.read } shouldBe (1..59).toList()
        library.tracks.map { it.mangaId to it.lastChapterRead } shouldBe listOf(KEPT to 59.0)
    }

    @Test
    fun `a self-hosted server's track stays on its page and doesn't count as progress`() = runTest {
        val serverTrack = track(OTHER, KOMGA_ID, 60.0)
        library = library.copy(tracks = setOf(serverTrack))

        mergeWorks(this).merge(KEPT, listOf(OTHER), leftOutPages = emptyList()).shouldNotBeNull()

        library.tracks shouldBe setOf(serverTrack)
        chapterNumbers(KEPT) { it.read } shouldBe (1..57).toList()
    }

    @Test
    fun `an entry that falls short of your progress says so and marks nothing`() = runTest {
        setChapters(chapters(KEPT, upTo = 12, readUpTo = 3), chapters(OTHER, upTo = 60, readUpTo = 57))
        val mergeWorks = mergeWorks(this)

        mergeWorks.shortfall(KEPT, listOf(OTHER)) shouldBe OpeningOutcome.PageBehind(pageMax = 12.0, progress = 57.0)
        mergeWorks.merge(KEPT, listOf(OTHER), leftOutPages = emptyList()).shouldNotBeNull()

        chapterNumbers(KEPT) { it.read } shouldBe (1..3).toList()
    }

    @Test
    fun `an entry that reaches your progress has no shortfall`() = runTest {
        mergeWorks(this).shortfall(KEPT, listOf(OTHER)).shouldBeNull()
    }

    @Test
    fun `bookmarks are copied to the same chapter and stay on their page`() = runTest {
        bookmark(OTHER, 30)

        mergeWorks(this).merge(KEPT, listOf(OTHER), leftOutPages = emptyList()).shouldNotBeNull()

        chapterNumbers(KEPT) { it.bookmark } shouldBe listOf(30)
        chapterNumbers(OTHER) { it.bookmark } shouldBe listOf(30)
    }

    @Test
    fun `an entry left out stays in the library and is refused for the kept one`() = runTest {
        mergeWorks(this).merge(KEPT, listOf(OTHER), leftOutPages = listOf(page(THIRD))).shouldNotBeNull()

        libraryIds() shouldBe listOf(KEPT, THIRD)
        library.links.isRefused(page(THIRD), page(KEPT)) shouldBe true
    }

    @Test
    fun `an entry left out doesn't inherit its link to the one that leaves`() = runTest {
        library = library.copy(links = WorkLinks.EMPTY.link(page(THIRD), "Third", page(OTHER)))
        val before = library
        val mergeWorks = mergeWorks(this)

        val snapshot = mergeWorks.merge(KEPT, listOf(OTHER), leftOutPages = listOf(page(THIRD))).shouldNotBeNull()

        library.links.workOf(page(THIRD)).shouldBeNull()
        library.links.isRefused(page(THIRD), page(KEPT)) shouldBe true
        mergeWorks.undo(snapshot) shouldBe true
        library shouldBe before
    }

    @Test
    fun `undoing leaves everything as it was`() = runTest {
        library = library.copy(
            tracks = setOf(
                track(KEPT, ANILIST_ID, 40.0),
                track(OTHER, ANILIST_ID, 59.0),
                track(OTHER, MYANIMELIST_ID, 55.0),
                track(OTHER, KOMGA_ID, 60.0),
            ),
            links = WorkLinks.EMPTY.link(page(EXTRA), "Extra", page(OTHER)).refuse(page(5), page(OTHER)),
        )
        bookmark(OTHER, 30)
        bookmark(KEPT, 31)
        val before = library
        val mergeWorks = mergeWorks(this)

        val snapshot = mergeWorks.merge(KEPT, listOf(OTHER), leftOutPages = listOf(page(THIRD))).shouldNotBeNull()
        (library == before) shouldBe false

        mergeWorks.undo(snapshot) shouldBe true
        library shouldBe before
    }

    @Test
    fun `undoing the last of two merges leaves the first`() = runTest {
        val mergeWorks = mergeWorks(this)
        mergeWorks.merge(KEPT, listOf(OTHER), leftOutPages = emptyList()).shouldNotBeNull()
        val afterFirstMerge = library

        val snapshot = mergeWorks.merge(KEPT, listOf(THIRD), leftOutPages = emptyList()).shouldNotBeNull()
        mergeWorks.undo(snapshot) shouldBe true

        library shouldBe afterFirstMerge
    }

    @Test
    fun `when the links can't be written nothing changes`() = runTest {
        val before = library
        areLinksWritable = false

        mergeWorks(this).merge(KEPT, listOf(OTHER), leftOutPages = emptyList()).shouldBeNull()

        library shouldBe before
    }

    @Test
    fun `when any later step fails everything is put back`() = runTest {
        library = library.copy(
            tracks = setOf(track(KEPT, ANILIST_ID, 40.0), track(OTHER, MYANIMELIST_ID, 55.0)),
        )
        val before = library
        val mergeWorks = mergeWorks(this)

        for (step in Step.entries) {
            failingStep = step

            mergeWorks.merge(KEPT, listOf(OTHER), leftOutPages = emptyList()).shouldBeNull()

            failingStep.shouldBeNull()
            library shouldBe before
        }
    }

    @Test
    fun `a merge ends even if the screen that asked for it closes`() = runTest {
        val writing = CompletableDeferred<Unit>()
        gate = writing
        val mergeWorks = mergeWorks(this)

        val screen = launch { val _ = mergeWorks.merge(KEPT, listOf(OTHER), leftOutPages = emptyList()) }
        testScheduler.runCurrent()
        screen.cancelAndJoin()
        val runningMerges = backgroundScope.coroutineContext.job.children.toList()
        writing.complete(Unit)
        runningMerges.joinAll()

        libraryIds() shouldBe listOf(KEPT, THIRD)
    }

    private companion object {
        const val MYANIMELIST_ID = 1L
        const val ANILIST_ID = 2L
        const val KOMGA_ID = 6L
        const val KEPT = 1L
        const val OTHER = 2L
        const val THIRD = 3L
        const val EXTRA = 4L
    }
}
