package minfus.challenge

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import eu.kanade.presentation.util.formattedMessage
import minfus.linked.ChapterElsewhere
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

/**
 * A chapter that doesn't open: completes the challenge behind [error], if it is one, or reads the chapter [elsewhere].
 *
 * [shouldOpenChallenge] tells whether to open the challenge right away rather than wait for Verify.
 */
@Composable
fun ChapterErrorDialog(
    error: Throwable,
    elsewhere: ChapterElsewhere?,
    sourceId: Long?,
    shouldOpenChallenge: () -> Boolean,
    onRetry: () -> Unit,
    onReadElsewhere: (ChapterElsewhere) -> Unit,
    onDismissRequest: () -> Unit,
) {
    val context = LocalContext.current
    val openChallenge = readerChallengeOpener(error, sourceId, onCleared = onRetry)
    LaunchedEffect(error) {
        if (openChallenge != null && shouldOpenChallenge()) openChallenge()
    }

    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(stringResource(MR.strings.chapter_error)) },
        text = { Text(with(context) { error.formattedMessage }) },
        confirmButton = {
            if (elsewhere != null) {
                TextButton(onClick = { onReadElsewhere(elsewhere) }) {
                    Text(stringResource(MR.strings.chapter_error_read_elsewhere, elsewhere.sourceName))
                }
            }
            TextButton(onClick = openChallenge ?: onRetry) {
                val label = if (openChallenge != null) MR.strings.cloudflare_verify else MR.strings.action_retry
                Text(stringResource(label))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) {
                Text(stringResource(MR.strings.action_close))
            }
        },
    )
}
