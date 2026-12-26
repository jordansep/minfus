package minfus.covers

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import coil3.BitmapImage
import coil3.Extras
import coil3.ImageLoader
import coil3.decode.BitmapFactoryDecoder
import coil3.decode.DecodeResult
import coil3.decode.DecodeUtils
import coil3.decode.Decoder
import coil3.decode.ImageSource
import coil3.fetch.SourceFetchResult
import coil3.gif.isAnimatedWebP
import coil3.gif.isGif
import coil3.request.Options
import coil3.request.bitmapConfig
import coil3.size.Dimension
import coil3.size.Scale
import eu.kanade.tachiyomi.data.coil.startsWithSystemFormat
import logcat.LogPriority
import okio.FileSystem
import okio.Path.Companion.toOkioPath
import tachiyomi.core.common.util.system.logcat
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import kotlin.coroutines.cancellation.CancellationException

/** Marks an image as the cover of a library entry, stored in [file]. */
class LibraryCoverMetadata(val file: File) : ImageSource.Metadata()

data class PixelSize(val width: Int, val height: Int) {

    /** Whether it fills [other], give or take the pixel lost to rounding while shrinking. */
    fun fills(other: PixelSize): Boolean = width >= other.width - 1 && height >= other.height - 1

    /** Whether filling [other] takes few enough of its pixels for a copy to be worth its space. */
    fun isMuchLargerThan(other: PixelSize): Boolean {
        return width >= other.width * WORTHWHILE_RATIO && height >= other.height * WORTHWHILE_RATIO
    }

    private companion object {
        const val WORTHWHILE_RATIO = 1.5
    }
}

/** Shows the small copy of a cover, or the original if the copy turns out to be damaged. */
private class SmallCoverDecoder(
    private val copy: File,
    private val original: ImageSource,
    private val options: Options,
    private val onDamaged: () -> Unit,
) : Decoder {

    override suspend fun decode(): DecodeResult {
        return try {
            val source = ImageSource(file = copy.toOkioPath(), fileSystem = FileSystem.SYSTEM)
            // Otherwise the memory cache would take the copy for the full size cover
            source.use { BitmapFactoryDecoder(it, options).decode() }.let { DecodeResult(it.image, isSampled = true) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logcat(LogPriority.WARN, e) { "Damaged small cover ${copy.name}" }
            onDamaged()
            BitmapFactoryDecoder(original, options).decode()
        }
    }
}

/** Shows a cover from its original and keeps the shrunk result as its small copy. */
private class SmallCoverCreator(
    private val cover: File,
    private val original: ImageSource,
    private val options: Options,
    private val cache: SmallCoverCache,
) : Decoder {

    override suspend fun decode(): DecodeResult {
        val modifiedAt = cover.lastModified()
        // A hardware bitmap would have to be read back from the GPU to save it
        val softwareExtras = options.extras.newBuilder()
            .set(Extras.Key.bitmapConfig, Bitmap.Config.ARGB_8888)
            .build()
        val result = BitmapFactoryDecoder(original, options.copy(extras = softwareExtras)).decode()

        val bitmap = (result.image as? BitmapImage)?.bitmap
        // JPEG has no transparency
        if (bitmap != null && !bitmap.hasAlpha()) {
            try {
                cache.save(cover, modifiedAt) { bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }
            } catch (e: IOException) {
                logcat(LogPriority.WARN, e) { "Failed to save small cover ${cover.name}" }
            }
        }
        return result
    }

    private companion object {
        const val JPEG_QUALITY = 90
    }
}

class SmallCoverDecoderFactory(private val cache: SmallCoverCache) : Decoder.Factory {

    override fun create(result: SourceFetchResult, options: Options, imageLoader: ImageLoader): Decoder? {
        val cover = (result.source.metadata as? LibraryCoverMetadata)?.file ?: return null
        val target = options.listCoverSize() ?: return null

        val copy = cache.get(cover)
        if (copy != null && copy.isWholeJpeg() && copy.imageSize()?.fills(target) == true) {
            return SmallCoverDecoder(copy, result.source, options, onDamaged = { cache.delete(cover) })
        }

        val source = result.source.source()
        val isStill = source.startsWithSystemFormat() &&
            !DecodeUtils.isGif(source) &&
            !DecodeUtils.isAnimatedWebP(source)
        if (!isStill || cover.imageSize()?.isMuchLargerThan(target) != true) return null
        return SmallCoverCreator(cover, result.source, options, cache)
    }

    /** The size asked for, or null if it's larger than a cover in a list, like the backdrop of an entry's page. */
    private fun Options.listCoverSize(): PixelSize? {
        if (scale != Scale.FILL) return null
        val width = (size.width as? Dimension.Pixels)?.px ?: return null
        val height = (size.height as? Dimension.Pixels)?.px ?: return null
        val screen = context.resources.displayMetrics
        val widestInList = minOf(screen.widthPixels, screen.heightPixels) / 2
        return PixelSize(width, height).takeIf { width <= widestInList }
    }
}

/** Whether the file has its end, as Android shows a JPEG that was cut short with the missing part in black. */
internal fun File.isWholeJpeg(): Boolean {
    return try {
        RandomAccessFile(this, "r").use { file ->
            file.seek(maxOf(0, file.length() - 2))
            file.readUnsignedShort() == JPEG_END
        }
    } catch (_: IOException) {
        // Too short, or cleared by Android just now
        false
    }
}

private const val JPEG_END = 0xffd9

private fun File.imageSize(): PixelSize? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    return PixelSize(bounds.outWidth, bounds.outHeight).takeIf { it.width > 0 && it.height > 0 }
}
