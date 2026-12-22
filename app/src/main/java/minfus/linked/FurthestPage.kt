package minfus.linked

import tachiyomi.domain.chapter.model.Chapter

/**
 * How many chapter numbers [pageChapters] has above the highest of [yourChapters], counting each number once so two
 * scanlations of a chapter count as one; all of them when your page has none.
 */
fun extraChapters(yourChapters: List<Chapter>, pageChapters: List<Chapter>): Int {
    val yourMax = highestChapter(yourChapters)
    return pageChapters
        .filter { it.isRecognizedNumber && (yourMax == null || it.chapterNumber > yourMax) }
        .distinctBy { it.chapterNumber }
        .size
}

/**
 * The linked page that goes furthest: the one with the highest numbered chapter, as long as it's above your page's
 * highest and reaches your [progress]. Null when your page ties or wins, or no linked page reaches your progress, as a
 * page below it may only be behind or number its chapters anew.
 */
fun <T> furthestLinkedPage(
    progress: Double?,
    yourChapters: List<Chapter>,
    linkedPages: List<Pair<T, List<Chapter>>>,
): T? {
    val yourMax = highestChapter(yourChapters)
    val (furthestPage, furthestMax) = linkedPages
        .mapNotNull { (page, chapters) -> highestChapter(chapters)?.let { page to it } }
        .filter { (_, pageMax) -> progress == null || pageMax >= progress }
        .maxByOrNull { (_, pageMax) -> pageMax }
        ?: return null
    if (yourMax != null && yourMax >= furthestMax) return null
    return furthestPage
}

/** The first unread chapter numbered above [progress], or the first unread numbered one when there's no progress. */
fun nextChapterAfter(progress: Double?, chapters: List<Chapter>): Chapter? {
    return chapters
        .filter { !it.read && it.isRecognizedNumber && (progress == null || it.chapterNumber > progress) }
        .minByOrNull { it.chapterNumber }
}

/** The highest recognised chapter number, or null when no chapter has one. */
fun highestChapter(chapters: List<Chapter>): Double? {
    return chapters.filter { it.isRecognizedNumber }.maxOfOrNull { it.chapterNumber }
}
