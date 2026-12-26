package minfus.linked

import android.content.Context
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import tachiyomi.domain.manga.interactor.GetFavorites
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.track.interactor.GetTracksPerManga
import tachiyomi.domain.track.model.Track
import java.io.File
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class TitleIndexTest {

    @TempDir
    lateinit var filesDir: File

    private val favorites = MutableStateFlow(listOf(work(1, "Solo Leveling"), work(2, "Pokémon Adventures")))
    private val tracks = MutableStateFlow(emptyMap<Long, List<Track>>())

    private fun work(id: Long, title: String) = Manga.create().copy(
        id = id,
        source = id,
        url = "/$id",
        title = title,
        favoriteAt = Instant.fromEpochSeconds(id),
    )

    private fun track(mangaId: Long, title: String) = Track(
        id = mangaId,
        mangaId = mangaId,
        trackerId = MYANIMELIST_ID,
        remoteId = mangaId,
        libraryId = null,
        title = title,
        lastChapterRead = 7.0,
        totalChapters = 0,
        status = 0,
        score = 0.0,
        remoteUrl = "",
        startDate = null,
        finishDate = null,
        private = false,
    )

    private fun TestScope.startIndex(): TitleIndex {
        val index = TitleIndex(
            context = mockk<Context> { every { filesDir } returns this@TitleIndexTest.filesDir },
            scope = backgroundScope,
            getFavorites = mockk<GetFavorites> { every { subscribe() } returns favorites },
            getTracksPerManga = mockk<GetTracksPerManga> { every { subscribe() } returns tracks },
            trackerManager = mockk {
                every { aniList.id } returns ANILIST_ID
                every { myAnimeList.id } returns MYANIMELIST_ID
                every { myAnimeList.isLoggedInFlow } returns flowOf(false)
                coEvery { myAnimeList.loadOAuth() } returns null
            },
            trackerListStore = mockk { every { followedWorks } returns flowOf(emptyList()) },
            networkHelper = lazy { error("Nothing is fetched here") },
            json = Json,
        )
        index.start()
        runCurrent()
        return index
    }

    @Test
    fun `a work is recognised once saved and no longer once removed`() = runTest {
        val index = startIndex()
        index.matcher.value.match("Berserk of Gluttony") shouldBe null

        favorites.value += work(3, "Berserk of Gluttony")
        runCurrent()
        index.matcher.value.match("Berserk of Gluttony") shouldBe TitleMatch.Exact(3, chapter = null)

        favorites.value = favorites.value.filterNot { it.id == 3L }
        runCurrent()
        index.matcher.value.match("Berserk of Gluttony") shouldBe null
    }

    @Test
    fun `a work is recognised by its new title`() = runTest {
        val index = startIndex()

        favorites.value = listOf(work(1, "Na Honjaman Rebeleop"))
        runCurrent()

        index.matcher.value.match("Na Honjaman Rebeleop") shouldBe TitleMatch.Exact(1, chapter = null)
        index.matcher.value.match("Solo Leveling") shouldBe null
    }

    @Test
    fun `a work is recognised by its tracker's title and chapter`() = runTest {
        val index = startIndex()

        tracks.value = mapOf(1L to listOf(track(1, "Only I Level Up")))
        runCurrent()

        index.matcher.value.match("Only I Level Up") shouldBe TitleMatch.Exact(1, chapter = 7.0)
    }

    @Test
    fun `a title two works share points to the first of the list`() = runTest {
        favorites.value = listOf(work(9, "Solo Leveling"), work(1, "Solo Leveling"))

        startIndex().matcher.value.match("Solo Leveling") shouldBe TitleMatch.Possible(9)
    }

    private companion object {
        const val MYANIMELIST_ID = 1L
        const val ANILIST_ID = 2L
    }
}
