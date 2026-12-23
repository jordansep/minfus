package minfus.linked

import androidx.activity.compose.LocalActivity
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

/** Goes on with the chapter [chapterId], which failed in the reader, on another page of its work that has it. */
@Composable
fun ReadElsewhereButton(chapterId: Long, modifier: Modifier = Modifier) {
    val readerActivity = LocalActivity.current as? ReaderActivity ?: return
    val chapterElsewhere by produceState<ChapterElsewhere?>(null, chapterId) {
        value = readerActivity.viewModel.findChapterElsewhere(chapterId)
    }
    chapterElsewhere?.let { elsewhere ->
        Button(onClick = { readerActivity.readElsewhere(elsewhere) }, modifier = modifier) {
            Text(stringResource(MR.strings.chapter_error_read_elsewhere, elsewhere.sourceName))
        }
    }
}
