package minfus.linked

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import mihon.app.di.appGraph

/**
 * Marks a browse item whose title matches a library work saved from any extension. Items already in the library from
 * this same extension are left to the existing in-library badge.
 */
@Composable
fun RecognizedWorkBadge(title: String, inLibraryHere: Boolean) {
    if (inLibraryHere) return

    val context = LocalContext.current
    val titleIndex = remember { context.appGraph.titleIndex }
    val matcher by titleIndex.matcher.collectAsState()
    val match = remember(matcher, title) { matcher.match(title) } ?: return

    val colorScheme = MaterialTheme.colorScheme
    val (color, textColor) = when (match) {
        is TitleMatch.Exact -> colorScheme.tertiary to colorScheme.onTertiary
        is TitleMatch.Possible -> colorScheme.surfaceVariant to colorScheme.onSurfaceVariant
    }
    // Styled like Badge, which keeps to one line and would cut " · cap. N" off on narrow covers
    Text(
        text = match.label,
        modifier = Modifier
            .background(color)
            .padding(horizontal = 3.dp, vertical = 1.dp),
        color = textColor,
        fontWeight = FontWeight.Medium,
        overflow = TextOverflow.Ellipsis,
        maxLines = 3,
        style = MaterialTheme.typography.bodySmall,
    )
}
