package minfus.challenge

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import logcat.LogPriority
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.util.system.logcat

/** A source the library update couldn't read until you complete the challenge at [url], and the works it left out. */
@Serializable
data class PendingChallenge(val sourceId: Long, val url: String, val mangaIds: Set<Long>)

/** The challenges the last library updates ran into, kept until an update of their source goes through. */
@Inject
@SingleIn(AppScope::class)
class PendingChallenges(
    preferenceStore: PreferenceStore,
    private val json: Json,
) {

    private val preference = preferenceStore.getObjectFromString(
        key = Preference.appStateKey("minfus_pending_challenges"),
        defaultValue = emptyList(),
        serializer = { json.encodeToString(it) },
        deserializer = ::decode,
    )

    fun get(): List<PendingChallenge> = preference.get()

    /** Records an update that read [updatedSources] and ran into [found], and returns what's pending after it. */
    @Synchronized
    fun record(updatedSources: Set<Long>, found: List<PendingChallenge>): List<PendingChallenge> {
        val pending = pendingAfterUpdate(get(), updatedSources, found)
        preference.set(pending)
        return pending
    }

    private fun decode(value: String): List<PendingChallenge> {
        return try {
            json.decodeFromString(value)
        } catch (e: SerializationException) {
            logcat(LogPriority.WARN, e) { "Couldn't read the pending challenges" }
            emptyList()
        }
    }
}

/**
 * What stays pending once an update has read [updatedSources]: the challenges it [found], each with the works its
 * source already left out before, and those of the sources it didn't read.
 */
fun pendingAfterUpdate(
    pending: List<PendingChallenge>,
    updatedSources: Set<Long>,
    found: List<PendingChallenge>,
): List<PendingChallenge> {
    val leftOutBefore = pending.associate { it.sourceId to it.mangaIds }
    val foundSources = found.map { it.sourceId }.toSet()
    val untouched = pending.filterNot { it.sourceId in updatedSources || it.sourceId in foundSources }
    return untouched + found.map { it.copy(mangaIds = leftOutBefore[it.sourceId].orEmpty() + it.mangaIds) }
}
