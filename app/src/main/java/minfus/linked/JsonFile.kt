package minfus.linked

import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** A Minfus file holding one value, kept out of the database so Mihon's schema and migrations stay untouched. */
internal class JsonFile<T>(
    private val file: File,
    private val serializer: KSerializer<T>,
    private val json: Json,
) {

    /** The saved value, or null when there's none or it can't be read. */
    fun read(): T? {
        if (!file.exists()) return null
        return try {
            json.decodeFromString(serializer, file.readText())
        } catch (e: Exception) {
            logcat(LogPriority.WARN, e) { "Couldn't read ${file.name}" }
            null
        }
    }

    fun write(value: T) {
        val tempFile = File("${file.path}.tmp")
        try {
            file.parentFile?.mkdirs()
            tempFile.writeText(json.encodeToString(serializer, value))
            // Replaces the file in one step, so a process death mid-write never leaves it half written
            Files.move(tempFile.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE)
        } catch (e: IOException) {
            logcat(LogPriority.WARN, e) { "Couldn't write ${file.name}" }
        }
    }
}
