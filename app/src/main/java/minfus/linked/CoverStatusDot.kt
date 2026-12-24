package minfus.linked

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

/** A dot for a library cover, in the same colours in both themes since the cover doesn't change with them. */
@Composable
fun CoverStatusDot(status: CoverStatus) {
    val color = when (status) {
        CoverStatus.Finished -> Color(0xFF4CAF50)
        CoverStatus.OnHiatus -> Color(0xFFFFB300)
        CoverStatus.Cancelled -> Color(0xFFF44336)
    }
    val description = stringResource(
        when (status) {
            CoverStatus.Finished -> MR.strings.cover_status_finished
            CoverStatus.OnHiatus -> MR.strings.publication_status_on_hiatus
            CoverStatus.Cancelled -> MR.strings.publication_status_cancelled
        },
    )
    Box(
        modifier = Modifier
            .size(12.dp)
            // Black stands out from a light cover and from one of the dot's colour, and the dot itself from a dark one
            .border(1.5.dp, Color.Black, CircleShape)
            .padding(1.dp)
            .background(color, CircleShape)
            .semantics { contentDescription = description },
    )
}
