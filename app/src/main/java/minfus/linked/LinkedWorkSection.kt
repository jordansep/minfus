package minfus.linked

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import mihon.app.di.appGraph
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Close
import mihon.icons.materialsymbols.rounded.CollectionsBookmark
import tachiyomi.domain.manga.model.Manga
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

/** What the manga page of [manga] shows about links, kept up to date with the library and the links. */
@Composable
fun rememberPageLinkState(manga: Manga): PageLinkState {
    val context = LocalContext.current
    val titleIndex = remember { context.appGraph.titleIndex }
    val linkStore = remember { context.appGraph.linkStore }
    val matcher by titleIndex.matcher.collectAsState()
    val links by linkStore.links.collectAsState()
    return remember(matcher, links, manga.source, manga.url, manga.title, manga.favorite) {
        links?.let { pageLinkState(matcher, it, manga.toPageRef(), manga.title, manga.favorite) }
            ?: PageLinkState.None
    }
}

/** The links of the page shown on its manga page, under the action row. */
@Composable
fun LinkedWorkSection(
    state: PageLinkState,
    page: PageRef,
    mangaId: Long,
    onOpenManga: (mangaId: Long) -> Unit,
) {
    when (state) {
        is PageLinkState.Work -> if (state.linkedPages.isNotEmpty()) AlsoOnRow(mangaId, state.linkedPages, onOpenManga)
        is PageLinkState.Linked -> LinkedToRow(work = state.work, page = page)
        else -> {}
    }
}

/**
 * Your work's linked pages, each with how many chapters it has beyond yours: tapping one opens it, its close icon asks
 * to unlink it.
 */
@Composable
private fun AlsoOnRow(workId: Long, linkedPages: List<LinkedPage>, onOpenManga: (mangaId: Long) -> Unit) {
    val context = LocalContext.current
    val linkStore = remember { context.appGraph.linkStore }
    val linkedChapters = remember { context.appGraph.linkedChapters }
    val scope = rememberCoroutineScope()
    val sourceNames by produceState(emptyMap(), linkedPages) {
        value = linkedPages.associate { it.page.sourceId to linkStore.sourceName(it.page.sourceId) }
    }
    val extraChapters by remember(workId) { linkedChapters.extraChapters(workId) }
        .collectAsStateWithLifecycle(emptyMap())
    val unlinkDescription = stringResource(MR.strings.link_remove)
    var pageToUnlink by remember { mutableStateOf<LinkedPage?>(null) }

    FlowRow(
        modifier = Modifier.padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = stringResource(MR.strings.linked_also_on), style = MaterialTheme.typography.bodyMedium)
        linkedPages.forEach { linkedPage ->
            InputChip(
                selected = false,
                onClick = { scope.launch { onOpenManga(linkStore.localMangaId(linkedPage)) } },
                label = {
                    val sourceName = sourceNames[linkedPage.page.sourceId].orEmpty()
                    val pageExtraChapters = extraChapters[linkedPage.page] ?: 0
                    Text(
                        text = if (pageExtraChapters > 0) {
                            stringResource(MR.strings.linked_page_extra_chapters, sourceName, pageExtraChapters)
                        } else {
                            sourceName
                        },
                    )
                },
                trailingIcon = {
                    Icon(
                        imageVector = MaterialSymbols.Rounded.Close,
                        contentDescription = unlinkDescription,
                        modifier = Modifier
                            .size(InputChipDefaults.IconSize)
                            .clickable(role = Role.Button) { pageToUnlink = linkedPage },
                    )
                },
            )
        }
    }

    pageToUnlink?.let { linkedPage ->
        UnlinkDialog(
            sourceName = sourceNames[linkedPage.page.sourceId].orEmpty(),
            onConfirm = { linkStore.unlink(linkedPage.page, linkedPage.work) },
            onDismissRequest = { pageToUnlink = null },
        )
    }
}

@Composable
private fun LinkedToRow(work: TitleEntry, page: PageRef) {
    val context = LocalContext.current
    val linkStore = remember { context.appGraph.linkStore }
    val sourceName by produceState("", page.sourceId) { value = linkStore.sourceName(page.sourceId) }
    var isConfirmingUnlink by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = MaterialSymbols.Rounded.CollectionsBookmark,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.tertiary,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = stringResource(MR.strings.linked_to_your_work_titled, work.title),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
        )
        TextButton(onClick = { isConfirmingUnlink = true }) {
            Text(text = stringResource(MR.strings.link_remove))
        }
    }

    if (isConfirmingUnlink) {
        UnlinkDialog(
            sourceName = sourceName,
            onConfirm = { linkStore.unlink(page, work.page) },
            onDismissRequest = { isConfirmingUnlink = false },
        )
    }
}

/** Unlinking also refuses the page for good, so it's never done on a single tap. */
@Composable
private fun UnlinkDialog(sourceName: String, onConfirm: () -> Unit, onDismissRequest: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(text = stringResource(MR.strings.link_remove_question, sourceName)) },
        text = { Text(text = stringResource(MR.strings.link_remove_consequence)) },
        confirmButton = {
            TextButton(
                onClick = {
                    onDismissRequest()
                    onConfirm()
                },
            ) {
                Text(text = stringResource(MR.strings.link_remove))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) {
                Text(text = stringResource(MR.strings.action_cancel))
            }
        },
    )
}

/**
 * Links a firm match as soon as its page opens, with an undo snackbar, and asks about a possible match. Your own saved
 * page and pages already linked never get here.
 */
@Composable
fun LinkPrompts(
    state: PageLinkState,
    page: PageRef,
    pageTitle: String,
    snackbarHostState: SnackbarHostState,
) {
    val context = LocalContext.current
    val linkStore = remember { context.appGraph.linkStore }
    // Remembered here, where it lasts as long as the screen: linking turns the state from Firm into Linked, which
    // takes AutoLink out of the composition, and its own scope with it
    val snackbarScope = rememberCoroutineScope()

    when (state) {
        is PageLinkState.Firm -> AutoLink(state.work, page, pageTitle, snackbarHostState, snackbarScope, linkStore)
        is PageLinkState.Possible -> LinkQuestion(state.work, page, pageTitle, linkStore)
        else -> {}
    }
}

@Composable
private fun AutoLink(
    work: TitleEntry,
    page: PageRef,
    pageTitle: String,
    snackbarHostState: SnackbarHostState,
    snackbarScope: CoroutineScope,
    linkStore: LinkStore,
) {
    val message = stringResource(MR.strings.linked_to_your_work)
    val undoLabel = stringResource(MR.strings.link_undo)

    LaunchedEffect(page, work.page) {
        linkStore.link(page, pageTitle, work.page)
        snackbarScope.launch {
            val result = snackbarHostState.showSnackbar(
                message = message,
                actionLabel = undoLabel,
                duration = SnackbarDuration.Long,
            )
            if (result == SnackbarResult.ActionPerformed) linkStore.unlink(page, work.page)
        }
    }
}

@Composable
private fun LinkQuestion(work: TitleEntry, page: PageRef, pageTitle: String, linkStore: LinkStore) {
    // Dismissing without an answer asks again the next time the page opens
    var isClosed by remember(page, work.page) { mutableStateOf(false) }
    if (isClosed) return

    AlertDialog(
        onDismissRequest = { isClosed = true },
        text = { Text(text = stringResource(MR.strings.link_question, work.title)) },
        confirmButton = {
            TextButton(
                onClick = {
                    isClosed = true
                    linkStore.link(page, pageTitle, work.page)
                },
            ) {
                Text(text = stringResource(MR.strings.link_answer_yes))
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    isClosed = true
                    linkStore.refuse(page, work.page)
                },
            ) {
                Text(text = stringResource(MR.strings.link_answer_no))
            }
        },
    )
}
