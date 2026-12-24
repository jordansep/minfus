package eu.kanade.tachiyomi.ui.library

import minfus.linked.CoverStatus
import tachiyomi.domain.library.model.LibraryManga

data class LibraryItem(
    val libraryManga: LibraryManga,
    val downloadCount: Int,
    val unreadCount: Long,
    val isLocal: Boolean,
    val sourceName: String,
    val sourceLanguage: String,
    val badges: Badges,
    /** A linked page goes further than your page and has a chapter after your progress. */
    val hasLinkedChapterAhead: Boolean,
    /** Null when the cover has no dot. */
    val coverStatus: CoverStatus?,
) {
    val id: Long = libraryManga.id

    /** Continue reading has a chapter to open: one of yours unread, or one on a linked page ahead. */
    val canContinueReading: Boolean = unreadCount > 0 || hasLinkedChapterAhead

    data class Badges(
        val downloadCount: Int,
        val unreadCount: Long,
        val isLocal: Boolean,
        val sourceLanguage: String,
    )
}
