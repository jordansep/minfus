package minfus.linked

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import mihon.app.di.appGraph
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.CollectionsBookmark
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource

/** Tells how many works the library has saved more than once, while there are any. */
@Composable
fun DuplicateWorksNotice(onClick: () -> Unit) {
    val context = LocalContext.current
    val duplicateWorks = remember { context.appGraph.duplicateWorks }
    val groups by duplicateWorks.groups.collectAsStateWithLifecycle()
    val duplicateCount = groups.orEmpty().size
    if (duplicateCount == 0) return

    Surface(color = MaterialTheme.colorScheme.secondaryContainer) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(MaterialTheme.padding.medium),
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.medium),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(imageVector = MaterialSymbols.Rounded.CollectionsBookmark, contentDescription = null)
            Text(
                text = stringResource(MR.strings.duplicate_works_notice, duplicateCount),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}
