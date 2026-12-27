package minfus.covers

import android.content.Context
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import java.io.File
import java.io.OutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Keeps a small copy of the library's covers, so lists don't decode the original each time.
 *
 * A copy carries the modification time of its original, and is only good while both match.
 */
@Inject
@SingleIn(AppScope::class)
class SmallCoverCache(
    private val context: Context,
) {

    // Android may clear it when space runs low, as the copies can be made again
    private val directory by lazy { File(context.cacheDir, "small_covers") }

    fun get(original: File): File? {
        val copy = copyOf(original)
        val copiedFrom = copy.lastModified()
        return copy.takeIf { copiedFrom != 0L && copiedFrom == original.lastModified() }
    }

    /**
     * Saves what [write] outputs as the copy of [original], unless it returns false.
     *
     * @param originalModifiedAt the modification time of [original] from before it was read.
     */
    fun save(original: File, originalModifiedAt: Long, write: (OutputStream) -> Boolean) {
        val _ = directory.mkdirs()
        val unfinished = File.createTempFile("cover", null, directory)
        try {
            val isReady = unfinished.outputStream().use(write) && unfinished.setLastModified(originalModifiedAt)
            if (!isReady) return
            val copy = copyOf(original)
            val _ = Files.move(unfinished.toPath(), copy.toPath(), StandardCopyOption.ATOMIC_MOVE)
            if (original.lastModified() != originalModifiedAt) {
                // The original was replaced or deleted meanwhile
                val _ = copy.delete()
            }
        } finally {
            val _ = unfinished.delete()
        }
    }

    fun delete(original: File) {
        val _ = copyOf(original).delete()
    }

    private fun copyOf(original: File) = File(directory, original.name)
}
