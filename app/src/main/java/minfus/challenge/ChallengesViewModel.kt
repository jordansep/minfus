package minfus.challenge

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.tachiyomi.data.library.LibraryUpdateWorker
import eu.kanade.tachiyomi.util.system.workManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import tachiyomi.domain.source.service.SourceManager

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
class ChallengesViewModel(
    private val context: Context,
    private val pendingChallenges: PendingChallenges,
    private val sourceManager: SourceManager,
) : ViewModel() {

    val state: StateFlow<State>
        field = MutableStateFlow(State())

    init {
        viewModelScope.launch(Dispatchers.IO) {
            val sources = pendingChallenges.get()
                .map { ChallengedSource(it.sourceId, sourceManager.getOrStub(it.sourceId).name, it.url) }
                .sortedBy { it.name }
            state.value = State(sources = sources, toOpen = sources.firstOrNull())
        }
    }

    /** Forgets the source to open once it's opened, so coming back without completing it doesn't open it again. */
    fun onOpened() = state.update { it.copy(toOpen = null) }

    /** Updates what [sourceId] left out and goes on with the next source. */
    fun onCleared(sourceId: Long) {
        LibraryUpdateWorker.retrySource(context.workManager, sourceId)
        state.update { it.afterClearing(sourceId) }
    }

    @Immutable
    data class ChallengedSource(val id: Long, val name: String, val url: String, val isCleared: Boolean = false)

    /** [sources] is null while they're read; [toOpen] is the one to open now without being asked. */
    @Immutable
    data class State(val sources: List<ChallengedSource>? = null, val toOpen: ChallengedSource? = null) {

        fun afterClearing(sourceId: Long): State {
            val updatedSources = sources.orEmpty().map { if (it.id == sourceId) it.copy(isCleared = true) else it }
            return State(sources = updatedSources, toOpen = updatedSources.firstOrNull { !it.isCleared })
        }
    }
}
