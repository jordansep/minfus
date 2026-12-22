package minfus.linked

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.presentation.util.formatChapterNumber
import mihon.core.navigation.LocalNavigator
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.domain.manga.model.asMangaCover
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.ScrollbarLazyColumn
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.LoadingScreen
import tachiyomi.presentation.core.util.plus

/** Lists the works saved more than once and merges each into the entry you choose. */
@Composable
fun DuplicateWorksScreen() {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val viewModel = metroViewModel<DuplicateWorksViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val undoableMerge by viewModel.undoableMerge.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    // A new merge replaces the snackbar of the one before, so only the last can be undone
    LaunchedEffect(undoableMerge) {
        val snapshot = undoableMerge ?: return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(
            message = context.stringResource(MR.strings.duplicate_works_merged),
            actionLabel = context.stringResource(MR.strings.link_undo),
            duration = SnackbarDuration.Long,
        )
        when (result) {
            SnackbarResult.ActionPerformed -> viewModel.undo(snapshot)
            SnackbarResult.Dismissed -> viewModel.forgetMerge(snapshot)
        }
    }

    Scaffold(
        topBar = { scrollBehavior ->
            AppBar(
                title = stringResource(MR.strings.duplicate_works),
                navigateUp = navigator::pop,
                scrollBehavior = scrollBehavior,
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { contentPadding ->
        val groups = state.groups
        when {
            groups == null -> LoadingScreen(Modifier.padding(contentPadding))
            groups.isEmpty() -> EmptyScreen(
                stringRes = MR.strings.duplicate_works_none,
                modifier = Modifier.padding(contentPadding),
            )
            else -> ScrollbarLazyColumn(
                contentPadding = contentPadding + PaddingValues(MaterialTheme.padding.medium),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.medium),
            ) {
                item(key = "hint") {
                    Text(
                        text = stringResource(MR.strings.duplicate_works_hint),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                items(items = groups, key = { group -> group.ids.joinToString() }) { group ->
                    GroupCard(
                        group = group,
                        isEnabled = !state.isChanging,
                        onKeep = { viewModel.keep(group, it) },
                        onToggleLeftOut = { viewModel.toggleLeftOut(group, it) },
                        onMerge = { viewModel.askToMerge(group) },
                        onNotTheSame = { viewModel.askIfDifferent(group) },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }
    }

    when (val dialog = state.dialog) {
        is DuplicateWorksViewModel.Dialog.Merge -> MergeDialog(
            group = dialog.group,
            shortfall = dialog.shortfall,
            onConfirm = { viewModel.merge(dialog.group) },
            onDismissRequest = viewModel::closeDialog,
        )
        is DuplicateWorksViewModel.Dialog.NotTheSame -> NotTheSameDialog(
            onConfirm = { viewModel.refuse(dialog.group) },
            onDismissRequest = viewModel::closeDialog,
        )
        null -> {}
    }
}

@Composable
private fun GroupCard(
    group: DuplicateWorksViewModel.Group,
    isEnabled: Boolean,
    onKeep: (DuplicateWorksViewModel.Entry) -> Unit,
    onToggleLeftOut: (DuplicateWorksViewModel.Entry) -> Unit,
    onMerge: () -> Unit,
    onNotTheSame: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(vertical = MaterialTheme.padding.small)) {
            group.entries.forEach { entry ->
                val isKept = entry.id == group.keptId
                val isLeftOut = entry.id in group.leftOutIds
                EntryRow(
                    entry = entry,
                    isKept = isKept,
                    isEnabled = isEnabled,
                    onKeep = { onKeep(entry) },
                    includeCheckbox = {
                        if (group.canLeaveOut) {
                            val description = stringResource(MR.strings.duplicate_works_include, entry.sourceName)
                            Checkbox(
                                checked = !isLeftOut,
                                onCheckedChange = { onToggleLeftOut(entry) },
                                modifier = Modifier.semantics { contentDescription = description },
                                // The last entry to merge can't be left out too: that's answering "Not the same"
                                enabled = isEnabled && !isKept && (isLeftOut || group.merged.size > 1),
                            )
                        }
                    },
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = MaterialTheme.padding.medium),
                horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small, Alignment.End),
            ) {
                TextButton(onClick = onNotTheSame, enabled = isEnabled) {
                    Text(text = stringResource(MR.strings.duplicate_works_not_the_same))
                }
                Button(onClick = onMerge, enabled = isEnabled) {
                    Text(text = stringResource(MR.strings.duplicate_works_merge))
                }
            }
        }
    }
}

@Composable
private fun EntryRow(
    entry: DuplicateWorksViewModel.Entry,
    isKept: Boolean,
    isEnabled: Boolean,
    onKeep: () -> Unit,
    includeCheckbox: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = isKept, enabled = isEnabled, role = Role.RadioButton, onClick = onKeep)
            .padding(horizontal = MaterialTheme.padding.medium, vertical = MaterialTheme.padding.small),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.medium),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = isKept, onClick = null, enabled = isEnabled)
        MangaCover.Book(
            data = entry.manga.asMangaCover(),
            modifier = Modifier.height(72.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.manga.title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(text = entry.sourceName, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = entry.highestChapter
                    ?.let { stringResource(MR.strings.duplicate_works_up_to_chapter, formatChapterNumber(it)) }
                    ?: stringResource(MR.strings.duplicate_works_no_chapters),
                style = MaterialTheme.typography.bodySmall,
            )
        }
        includeCheckbox()
    }
}

@Composable
private fun MergeDialog(
    group: DuplicateWorksViewModel.Group,
    shortfall: OpeningOutcome.PageBehind?,
    onConfirm: () -> Unit,
    onDismissRequest: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(text = stringResource(MR.strings.duplicate_works_merge_question)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small)) {
                Text(text = stringResource(MR.strings.duplicate_works_merge_kept, nameOf(group.kept)))
                Text(text = stringResource(MR.strings.duplicate_works_merge_linked, namesOf(group.merged)))
                if (group.leftOut.isNotEmpty()) {
                    Text(text = stringResource(MR.strings.duplicate_works_merge_left_out, namesOf(group.leftOut)))
                }
                if (shortfall != null) {
                    Text(
                        text = stringResource(
                            MR.strings.duplicate_works_merge_behind,
                            formatChapterNumber(shortfall.pageMax),
                            formatChapterNumber(shortfall.progress),
                        ),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onDismissRequest()
                    onConfirm()
                },
            ) {
                Text(text = stringResource(MR.strings.duplicate_works_merge))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) {
                Text(text = stringResource(MR.strings.action_cancel))
            }
        },
    )
}

/** The title goes along with the extension, as both entries may come from the same one. */
private fun nameOf(entry: DuplicateWorksViewModel.Entry) = "${entry.manga.title} (${entry.sourceName})"

private fun namesOf(entries: List<DuplicateWorksViewModel.Entry>) = entries.joinToString(transform = ::nameOf)

/** The answer is for good, so it's never given on a single tap. */
@Composable
private fun NotTheSameDialog(onConfirm: () -> Unit, onDismissRequest: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(text = stringResource(MR.strings.duplicate_works_not_the_same_question)) },
        text = { Text(text = stringResource(MR.strings.duplicate_works_not_the_same_consequence)) },
        confirmButton = {
            TextButton(
                onClick = {
                    onDismissRequest()
                    onConfirm()
                },
            ) {
                Text(text = stringResource(MR.strings.duplicate_works_not_the_same))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) {
                Text(text = stringResource(MR.strings.action_cancel))
            }
        },
    )
}
