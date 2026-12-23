package minfus.linked

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import eu.kanade.presentation.library.components.CommonMangaItemDefaults
import eu.kanade.presentation.util.formatChapterNumber
import mihon.app.di.appGraph
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.automirroredrounded.Help
import mihon.icons.materialsymbols.rounded.CollectionsBookmark
import tachiyomi.domain.manga.model.Manga
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.Badge
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Marks a browse item that is linked to a library work, or whose title matches one saved from any extension. Items
 * already in the library from this same extension are left to the existing in-library badge.
 */
@Composable
fun RecognizedWorkBadge(manga: Manga) {
    if (manga.favorite) return

    val context = LocalContext.current
    val titleIndex = remember { context.appGraph.titleIndex }
    val linkStore = remember { context.appGraph.linkStore }
    val matcher by titleIndex.matcher.collectAsState()
    val links by linkStore.links.collectAsState()
    val match = remember(matcher, links, manga.source, manga.url, manga.title) {
        links?.let { recognize(matcher, it, manga.toPageRef(), manga.title) }
    } ?: return

    when (match) {
        is TitleMatch.Exact -> FirmMatchBadges(chapter = match.chapter)
        is TitleMatch.Possible -> PossibleMatchBadge()
    }
}

/** Dims the cover of a browse item saved in the library or linked to a work that is. */
@Composable
fun browseCoverAlpha(manga: Manga): Float {
    val context = LocalContext.current
    val linkStore = remember { context.appGraph.linkStore }
    val linkedMangaIds by linkStore.linkedMangaIds.collectAsState()
    val isInLibrary = manga.favorite || manga.id in linkedMangaIds
    return if (isInLibrary) CommonMangaItemDefaults.BrowseFavoriteCoverAlpha else 1f
}

/** The in-library icon, coloured apart from the one for works saved from this same extension, then the chapter. */
@Composable
private fun FirmMatchBadges(chapter: Double?) {
    val colorScheme = MaterialTheme.colorScheme
    val inLibraryDescription = stringResource(MR.strings.in_library)
    Badge(
        imageVector = MaterialSymbols.Rounded.CollectionsBookmark,
        modifier = Modifier.clearAndSetSemantics { contentDescription = inLibraryDescription },
        color = colorScheme.tertiary,
        iconColor = colorScheme.onTertiary,
    )

    if (chapter == null) return
    val chapterNumber = formatChapterNumber(chapter)
    val chapterDescription = stringResource(MR.strings.display_mode_chapter, chapterNumber)
    Badge(
        text = chapterNumber,
        modifier = Modifier.clearAndSetSemantics { contentDescription = chapterDescription },
        color = colorScheme.tertiary,
        textColor = colorScheme.onTertiary,
    )
}

@Composable
private fun PossibleMatchBadge() {
    val colorScheme = MaterialTheme.colorScheme
    val possibleMatchDescription = stringResource(MR.strings.possible_match)
    Badge(
        imageVector = MaterialSymbols.AutoMirroredRounded.Help,
        modifier = Modifier.clearAndSetSemantics { contentDescription = possibleMatchDescription },
        color = colorScheme.surfaceVariant,
        iconColor = colorScheme.onSurfaceVariant,
    )
}
