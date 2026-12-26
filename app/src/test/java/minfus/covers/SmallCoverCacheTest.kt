package minfus.covers

import android.content.Context
import eu.kanade.tachiyomi.data.cache.CoverCache
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.TestScope
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.junit.jupiter.api.io.TempDirDeletionStrategy
import tachiyomi.domain.manga.model.Manga
import java.io.File
import java.io.IOException

class SmallCoverCacheTest {

    // Windows may still hold the files when they're cleaned up
    @TempDir(deletionStrategy = TempDirDeletionStrategy.IgnoreFailures::class)
    lateinit var directory: File

    private val context = mockk<Context> {
        every { cacheDir } answers { File(directory, "cache") }
        every { getExternalFilesDir(any()) } answers { File(directory, firstArg<String>()).also { it.mkdirs() } }
    }
    private val cache = SmallCoverCache(context)

    @Test
    fun `a saved copy is found again`() {
        val original = cover(modifiedAt = 1_000_000)

        cache.save(original, "small")

        cache.get(original)?.readText() shouldBe "small"
    }

    @Test
    fun `the copy of a replaced cover isn't used`() {
        val original = cover(modifiedAt = 1_000_000)
        cache.save(original, "small")

        original.setLastModified(2_000_000) shouldBe true

        cache.get(original) shouldBe null
    }

    @Test
    fun `a newer copy takes the place of the old one`() {
        val original = cover(modifiedAt = 1_000_000)
        cache.save(original, "small")

        cache.save(original, "larger")

        cache.get(original)?.readText() shouldBe "larger"
    }

    @Test
    fun `a cover replaced or deleted while it's copied leaves no copy`() {
        val replaced = cover(modifiedAt = 1_000_000)
        cache.save(replaced, 1_000_000) { replaced.setLastModified(2_000_000) }
        hasCopy(replaced) shouldBe false

        val deleted = cover(modifiedAt = 1_000_000)
        cache.save(deleted, 1_000_000) { deleted.delete() }
        hasCopy(deleted) shouldBe false
    }

    @Test
    fun `a copy that couldn't be written leaves no copy`() {
        val original = cover(modifiedAt = 1_000_000)

        cache.save(original, 1_000_000) { false }
        val failure = runCatching { cache.save(original, 1_000_000) { throw IOException() } }

        failure.isFailure shouldBe true
        hasCopy(original) shouldBe false
    }

    @Test
    fun `deleting a work's covers deletes their copies`() {
        val coverCache = CoverCache(TestScope(), context, cache)
        val manga = Manga.create().copy(id = 7, thumbnailUrl = "https://example.org/cover.jpg")
        val siteCover = coverCache.getCoverFile(manga.thumbnailUrl)!!.also { it.writeText("site") }
        val customCover = coverCache.getCustomCoverFile(manga.id)
            .also { it.parentFile!!.mkdirs() }
            .also { it.writeText("custom") }
        cache.save(siteCover, "small site")
        cache.save(customCover, "small custom")

        coverCache.deleteFromCache(manga)
        hasCopy(siteCover) shouldBe false
        hasCopy(customCover) shouldBe true

        coverCache.deleteFromCache(manga, deleteCustomCover = true)
        hasCopy(customCover) shouldBe false
    }

    @Test
    fun `a copy fills what it was made for, but nothing larger`() {
        val copy = PixelSize(319, 480)

        copy.fills(PixelSize(320, 480)) shouldBe true
        copy.fills(PixelSize(120, 180)) shouldBe true
        copy.fills(PixelSize(490, 735)) shouldBe false
    }

    @Test
    fun `only covers much larger than they look are worth a copy`() {
        val shown = PixelSize(320, 480)

        PixelSize(700, 1050).isMuchLargerThan(shown) shouldBe true
        PixelSize(350, 525).isMuchLargerThan(shown) shouldBe false
        PixelSize(1200, 500).isMuchLargerThan(shown) shouldBe false
    }

    @Test
    fun `a copy that was cut short or is missing isn't whole`() {
        val copy = File(directory, "copy")

        copy.writeBytes(byteArrayOf(0xff.toByte(), 0xd8.toByte(), 1, 0xff.toByte(), 0xd9.toByte()))
        copy.isWholeJpeg() shouldBe true

        copy.writeBytes(byteArrayOf(0xff.toByte(), 0xd8.toByte(), 1))
        copy.isWholeJpeg() shouldBe false

        copy.writeBytes(byteArrayOf())
        copy.isWholeJpeg() shouldBe false

        File(directory, "missing").isWholeJpeg() shouldBe false
    }

    // By name, as antivirus software on Windows leaves its own files in the directory for a while
    private fun hasCopy(original: File) = File(directory, "cache/small_covers/${original.name}").exists()

    private fun cover(modifiedAt: Long): File {
        return File(directory, "cover").apply {
            writeText("original")
            setLastModified(modifiedAt) shouldBe true
        }
    }

    private fun SmallCoverCache.save(original: File, content: String) {
        save(original, original.lastModified()) {
            it.write(content.toByteArray())
            true
        }
    }
}
