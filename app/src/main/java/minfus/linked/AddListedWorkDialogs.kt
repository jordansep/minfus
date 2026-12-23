package minfus.linked

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

/** Shown while the page of a work of your lists is fetched, before it's added. */
@Composable
fun FetchingPageDialog(onCancel: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCancel,
        text = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularProgressIndicator()
                Text(text = stringResource(MR.strings.listed_work_fetching))
            }
        },
        confirmButton = {
            TextButton(onClick = onCancel) {
                Text(text = stringResource(MR.strings.action_cancel))
            }
        },
        // It opens under the finger of a long press, so only back and the button cancel it
        properties = DialogProperties(dismissOnClickOutside = false),
    )
}

/**
 * Asks whether the page of [addition] is the work of your lists it matched. [onAnswer] gets the link to save it with,
 * null when it isn't that work; dismissing it adds nothing.
 */
@Composable
fun ListedWorkQuestion(
    addition: ListedAddition,
    onAnswer: (ListLink?) -> Unit,
    onDismissRequest: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        text = { Text(text = stringResource(MR.strings.listed_work_question, addition.link.work.title)) },
        confirmButton = {
            TextButton(
                onClick = {
                    onDismissRequest()
                    onAnswer(addition.link)
                },
            ) {
                Text(text = stringResource(MR.strings.link_answer_yes))
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    onDismissRequest()
                    onAnswer(null)
                },
            ) {
                Text(text = stringResource(MR.strings.link_answer_no))
            }
        },
    )
}
