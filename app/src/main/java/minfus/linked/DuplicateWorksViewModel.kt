package minfus.linked

import android.content.Context
import android.widget.Toast
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.icerock.moko.resources.StringResource
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import mihon.core.metro.AppCoroutineScope
import tachiyomi.core.common.util.lang.SubscriberGate
import tachiyomi.domain.manga.interactor.GetMangaWithChapters
import tachiyomi.domain.manga.model.Manga
import tachiyomi.i18n.MR
import kotlin.time.Duration.Companion.seconds

/** Tells about a failed merge over any screen, as a snackbar would go away with the one that asked for it. */
@Inject
class MergeFailureToast(private val context: Context) {

    suspend fun show(message: StringResource) {
        withContext(Dispatchers.Main) { context.toast(message, Toast.LENGTH_LONG) }
    }
}

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
class DuplicateWorksViewModel(
    // Merges run here to tell you when one fails even if you've left the screen
    @AppCoroutineScope private val appScope: CoroutineScope,
    private val mergeFailureToast: MergeFailureToast,
    private val duplicateWorks: DuplicateWorks,
    private val linkStore: LinkStore,
    private val mergeWorks: MergeWorks,
    private val getMangaWithChapters: GetMangaWithChapters,
) : ViewModel() {

    private val subscriberGate = SubscriberGate()

    /** What you chose for a group, by the ids of its entries, so a group that changes is proposed again. */
    private val choices = MutableStateFlow<Map<Set<Long>, Choice>>(emptyMap())

    private val dialog = MutableStateFlow<Dialog?>(null)

    private val isChanging = MutableStateFlow(false)

    private val changeMutex = Mutex()

    /** The last merge while it can be undone; kept here so rotating the screen doesn't lose it. */
    val undoableMerge: StateFlow<MergeSnapshot?>
        field = MutableStateFlow<MergeSnapshot?>(null)

    private val entryGroups: Flow<List<List<Entry>>> = duplicateWorks.groups
        .filterNotNull()
        .flatMapLatest { groups ->
            // combine() over no flows never emits
            if (groups.isEmpty()) return@flatMapLatest flowOf(emptyList())
            combine(groups.map(::entriesOf)) { it.toList() }
        }
        .flowOn(Dispatchers.IO)

    val state: StateFlow<State> = combine(entryGroups, choices, dialog, isChanging) { groups, choices, dialog, busy ->
        State(
            groups = groups.map { entries -> toGroup(entries, choices) },
            dialog = dialog,
            isChanging = busy,
        )
    }
        .stateIn(viewModelScope + subscriberGate, subscriberGate.whileSubscribed(5.seconds), State())

    private fun entriesOf(works: List<TitleEntry>): Flow<List<Entry>> {
        val entries = works.map { work ->
            flow { emitAll(getMangaWithChapters.subscribe(work.mangaId)) }
                .map { (manga, chapters) ->
                    Entry(work, manga, linkStore.sourceName(manga.source), highestChapter(chapters))
                }
        }
        return combine(entries) { it.toList() }
    }

    private fun toGroup(entries: List<Entry>, choices: Map<Set<Long>, Choice>): Group {
        val choice = choices[entries.map { it.id }.toSet()]
        return Group(
            entries = entries,
            keptId = choice?.keptId ?: proposedWork(entries.associate { it.work to it.highestChapter }).mangaId,
            leftOutIds = choice?.leftOutIds.orEmpty(),
        )
    }

    fun keep(group: Group, entry: Entry) = choose(group, Choice(entry.id, group.leftOutIds - entry.id))

    fun toggleLeftOut(group: Group, entry: Entry) {
        val isLeftOut = entry.id in group.leftOutIds
        val leftOutIds = if (isLeftOut) group.leftOutIds - entry.id else group.leftOutIds + entry.id
        choose(group, Choice(group.keptId, leftOutIds))
    }

    private fun choose(group: Group, choice: Choice) = choices.update { it + (group.ids to choice) }

    fun askToMerge(group: Group) {
        viewModelScope.launch {
            val shortfall = mergeWorks.shortfall(group.keptId, group.merged.map { it.id })
            dialog.value = Dialog.Merge(group, shortfall)
        }
    }

    fun askIfDifferent(group: Group) {
        dialog.value = Dialog.NotTheSame(group)
    }

    fun closeDialog() {
        dialog.value = null
    }

    fun merge(group: Group) = change {
        val snapshot = mergeWorks.merge(
            keptId = group.keptId,
            mergedIds = group.merged.map { it.id },
            leftOutPages = group.leftOut.map { it.work.page },
        )
        if (snapshot == null) {
            mergeFailureToast.show(MR.strings.duplicate_works_merge_failed)
            return@change
        }
        // Merging the group again before it leaves the list would record its merged state as the original
        duplicateWorks.groups.first { groups ->
            groups.orEmpty().none { works -> works.map { it.mangaId }.toSet() == group.ids }
        }
        undoableMerge.value = snapshot
    }

    fun undo(snapshot: MergeSnapshot) {
        forgetMerge(snapshot)
        change {
            if (!mergeWorks.undo(snapshot)) {
                mergeFailureToast.show(MR.strings.duplicate_works_undo_failed)
            }
        }
    }

    fun forgetMerge(snapshot: MergeSnapshot) {
        val _ = undoableMerge.compareAndSet(expect = snapshot, update = null)
    }

    fun refuse(group: Group) = linkStore.refuseEachOther(group.entries.map { it.work.page })

    /** Changes wait for the one running, so an undo tapped during a merge isn't lost. */
    private fun change(block: suspend () -> Unit) {
        appScope.launch {
            changeMutex.withLock {
                isChanging.value = true
                block()
                isChanging.value = false
            }
        }
    }

    private data class Choice(val keptId: Long, val leftOutIds: Set<Long>)

    /** A library entry of a duplicate work; [highestChapter] is null when it has no numbered chapters. */
    @Immutable
    data class Entry(
        val work: TitleEntry,
        val manga: Manga,
        val sourceName: String,
        val highestChapter: Double?,
    ) {
        val id: Long
            get() = manga.id
    }

    @Immutable
    data class Group(val entries: List<Entry>, val keptId: Long, val leftOutIds: Set<Long>) {
        val ids: Set<Long> = entries.map { it.id }.toSet()
        val kept: Entry = entries.first { it.id == keptId }
        val leftOut: List<Entry> = entries.filter { it.id in leftOutIds }
        val merged: List<Entry> = entries - kept - leftOut.toSet()

        /** With two entries, leaving one out would be answering that they aren't the same. */
        val canLeaveOut: Boolean = entries.size > 2
    }

    /** [groups] is null until the links and the chapters have been read. */
    @Immutable
    data class State(
        val groups: List<Group>? = null,
        val dialog: Dialog? = null,
        val isChanging: Boolean = false,
    )

    sealed interface Dialog {
        /** [shortfall] is set when the kept entry doesn't reach your progress, so nothing will be marked read. */
        data class Merge(val group: Group, val shortfall: OpeningOutcome.PageBehind?) : Dialog

        data class NotTheSame(val group: Group) : Dialog
    }
}
