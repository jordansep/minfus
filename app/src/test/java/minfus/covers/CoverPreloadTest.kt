package minfus.covers

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class CoverPreloadTest {

    private val visibleItems = (3..14).toList()

    @Test
    fun `each level reaches further past the screen`() {
        CoverPreload.STANDARD.itemsAfter(visibleItems) shouldBe 15..20
        CoverPreload.RECOMMENDED.itemsAfter(visibleItems) shouldBe 15..26
        CoverPreload.EXTRA.itemsAfter(visibleItems) shouldBe 15..38
    }

    @Test
    fun `off, or nothing on screen, leaves nothing to download`() {
        CoverPreload.OFF.itemsAfter(visibleItems).isEmpty() shouldBe true
        CoverPreload.EXTRA.itemsAfter(emptyList()).isEmpty() shouldBe true
    }
}
