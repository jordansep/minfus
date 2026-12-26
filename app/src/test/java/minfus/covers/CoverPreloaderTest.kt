package minfus.covers

import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.domain.manga.model.MangaCover
import kotlin.time.Duration.Companion.milliseconds

class CoverPreloaderTest {

    private val downloaded = mutableListOf<String?>()

    @Test
    fun `nothing downloads without room, and it does once there is`() = runTest {
        var hasRoom = false
        val preloader = CoverPreloader(hasRoom = { hasRoom }, download = { downloaded += it.url })

        preloader.preload(covers("a", "b"))
        downloaded.shouldBeEmpty()

        hasRoom = true
        preloader.preload(covers("a", "b"))
        downloaded shouldContainExactly listOf("a", "b")
    }

    @Test
    fun `it stops as soon as the room runs out`() = runTest {
        val preloader = CoverPreloader(hasRoom = { downloaded.size < 2 }, download = { downloaded += it.url })

        preloader.preload(covers("a", "b", "c", "d"))

        downloaded shouldContainExactly listOf("a", "b")
    }

    @Test
    fun `each cover is tried once, and ones without a url never`() = runTest {
        val preloader = CoverPreloader(hasRoom = { true }, download = { downloaded += it.url })

        preloader.preload(covers("a", null, "b"))
        preloader.preload(covers("b", "c"))

        downloaded shouldContainExactly listOf("a", "b", "c")
    }

    @Test
    fun `only a few download at once`() = runTest {
        var active = 0
        var mostActive = 0
        val preloader = CoverPreloader(
            hasRoom = { true },
            download = {
                mostActive = maxOf(mostActive, ++active)
                delay(100.milliseconds)
                active--
            },
        )

        preloader.preload(covers("a", "b", "c", "d", "e"))

        mostActive shouldBe CoverPreloader.COVERS_AT_ONCE
    }

    private fun covers(vararg urls: String?) = urls.map {
        MangaCover(mangaId = 1, sourceId = 1, isMangaFavorite = false, url = it, lastModified = null)
    }
}
