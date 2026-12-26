package minfus.covers

import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.MR

/**
 * How many covers to download before they're seen.
 *
 * @property screens the covers to download, as a number of times those on screen.
 */
enum class CoverPreload(val titleRes: StringResource, private val screens: Double) {
    OFF(MR.strings.cover_preload_off, 0.0),
    STANDARD(MR.strings.cover_preload_standard, 0.5),
    RECOMMENDED(MR.strings.cover_preload_recommended, 1.0),
    EXTRA(MR.strings.cover_preload_extra, 2.0),
    ;

    /** The indexes of the items to download ahead, given those on screen. */
    fun itemsAfter(visibleItems: List<Int>): IntRange {
        val last = visibleItems.lastOrNull() ?: return IntRange.EMPTY
        return last + 1..last + (visibleItems.size * screens).toInt()
    }
}
