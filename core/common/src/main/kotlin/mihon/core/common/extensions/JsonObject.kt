package mihon.core.common.extensions

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

val JsonObjectEmpty = JsonObject(emptyMap())

val JsonObjectEmptyBytes = byteArrayOf(0x7B, 0x7D)

val JsonObject.Companion.EMPTY: JsonObject
    inline get() = JsonObjectEmpty

fun JsonObject.toByteArray(): ByteArray = toString().encodeToByteArray()

fun ByteArray.toJsonObject(): JsonObject {
    // Nearly every chapter and manga row holds an empty one, and parsing it is slow over a whole list
    if (contentEquals(JsonObjectEmptyBytes)) return JsonObjectEmpty
    return Json.decodeFromString<JsonObject>(decodeToString())
}
