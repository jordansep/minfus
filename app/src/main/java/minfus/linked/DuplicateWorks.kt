package minfus.linked

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import mihon.core.metro.AppCoroutineScope

/** The library works saved more than once, each as the group of its entries. */
@Inject
@SingleIn(AppScope::class)
class DuplicateWorks(
    @AppCoroutineScope scope: CoroutineScope,
    titleIndex: TitleIndex,
    linkStore: LinkStore,
) {

    /** Null until the links have been read: until then a refused pair would be offered again. */
    val groups: StateFlow<List<List<TitleEntry>>?> = titleIndex.matcher
        .combine(linkStore.links.filterNotNull(), ::duplicateGroups)
        .flowOn(Dispatchers.Default)
        // The last groups are kept while nobody watches, so the library notice doesn't flicker on return
        .stateIn(scope, SharingStarted.WhileSubscribed(), null)
}

/**
 * Groups the entries that are surely the same work: first those sharing an AniList or MyAnimeList id, then those
 * sharing a title. Two entries that conflict never end up in one group, not even through a third: that one joins the
 * one saved first.
 */
fun duplicateGroups(matcher: TitleMatcher, links: WorkLinks): List<List<TitleEntry>> {
    val entries = matcher.entries.sortedWith(compareBy({ it.savedAt }, { it.mangaId }))
    val positions = entries.withIndex().associate { (position, entry) -> entry.mangaId to position }

    val positionsById = entries
        .flatMapIndexed { position, entry -> entry.remoteIds.map { remoteId -> remoteId.toPair() to position } }
        .groupBy(keySelector = { it.first }, valueTransform = { it.second })
        .values
    val positionsByTitle = matcher.mangaIdsByKey.values.map { mangaIds -> mangaIds.map(positions::getValue) }

    val groupOfPosition = entries.mapTo(mutableListOf()) { listOf(it) }
    for ((position, otherPosition) in pairsOf(positionsById) + pairsOf(positionsByTitle)) {
        val group = groupOfPosition[position]
        val otherGroup = groupOfPosition[otherPosition]
        if (group === otherGroup) continue
        val isConflicting = group.any { entry -> otherGroup.any { conflict(entry, it, links) } }
        if (isConflicting) continue

        val joinedGroup = group + otherGroup
        joinedGroup.forEach { groupOfPosition[positions.getValue(it.mangaId)] = joinedGroup }
    }
    return groupOfPosition
        .filter { it.size > 1 }
        .distinctBy { group -> group.first().mangaId }
        .map { group -> group.sortedBy { positions.getValue(it.mangaId) } }
}

/** Every pair of positions sharing a key, the ones saved first ahead. */
private fun pairsOf(positionsByKey: Collection<List<Int>>): List<Pair<Int, Int>> {
    return positionsByKey
        .filter { it.size > 1 }
        .flatMap { positions ->
            val sortedPositions = positions.sorted()
            sortedPositions.flatMapIndexed { index, position ->
                sortedPositions.drop(index + 1).map { otherPosition -> position to otherPosition }
            }
        }
        .distinct()
        .sortedWith(compareBy({ it.first }, { it.second }))
}

/** Whether the entries are different works: their ids differ on a tracker, or you said so. */
private fun conflict(entry: TitleEntry, otherEntry: TitleEntry, links: WorkLinks): Boolean {
    val hasDifferentIds = entry.remoteIds.any { (trackerId, remoteId) ->
        val otherRemoteId = otherEntry.remoteIds[trackerId]
        otherRemoteId != null && otherRemoteId != remoteId
    }
    return hasDifferentIds ||
        links.isRefused(entry.page, otherEntry.page) ||
        links.isRefused(otherEntry.page, entry.page)
}

/** The entry proposed to stay: the one with the highest numbered chapter and, when tied, the one saved first. */
fun proposedWork(highestChapters: Map<TitleEntry, Double?>): TitleEntry {
    return highestChapters.entries
        .sortedWith(
            compareByDescending<Map.Entry<TitleEntry, Double?>, Double?>(nullsFirst()) { it.value }
                .thenBy { it.key.savedAt }
                .thenBy { it.key.mangaId },
        )
        .first()
        .key
}
