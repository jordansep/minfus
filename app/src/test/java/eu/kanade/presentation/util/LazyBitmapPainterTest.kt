package eu.kanade.presentation.util

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Test

class LazyBitmapPainterTest {

    private var bitmapsCreated = 0

    private val painter = LazyBitmapPainter {
        bitmapsCreated++
        mockk<ImageBitmap> {
            every { width } returns 330
            every { height } returns 330
        }
    }

    @Test
    fun `a painter that is never drawn doesn't create its bitmap`() {
        val _ = painter

        bitmapsCreated shouldBe 0
    }

    @Test
    fun `the bitmap is created once, when it's needed`() {
        repeat(2) { painter.intrinsicSize shouldBe Size(330f, 330f) }

        bitmapsCreated shouldBe 1
    }
}
