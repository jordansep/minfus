package eu.kanade.presentation.util

import android.content.res.Resources
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap

/**
 * Create a Painter that draws a drawable resource as a bitmap.
 * Use this only if [androidx.compose.ui.res.painterResource] doesn't work.
 *
 * @param id the resource identifier
 * @return the painter associated with the resource
 */
@Composable
fun rememberResourceBitmapPainter(@DrawableRes id: Int): Painter {
    val context = LocalContext.current
    return remember(id) {
        LazyBitmapPainter {
            val drawable = ContextCompat.getDrawable(context, id)
                ?: throw Resources.NotFoundException()
            drawable.toBitmap().asImageBitmap()
        }
    }
}

/** Every cover gets an error painter but few ever draw it, so its bitmap is only made once it's needed. */
internal class LazyBitmapPainter(createBitmap: () -> ImageBitmap) : Painter() {
    private val bitmapPainter by lazy(LazyThreadSafetyMode.NONE) { BitmapPainter(createBitmap()) }

    override val intrinsicSize: Size
        get() = bitmapPainter.intrinsicSize

    override fun DrawScope.onDraw() {
        with(bitmapPainter) { draw(size) }
    }
}
