package minfus.linked

import tachiyomi.domain.chapter.model.Chapter

/**
 * Your progress on a work: the furthest of its trackers' chapters and its entry's read chapters, or null when none of
 * them has any.
 */
fun yourProgress(trackerChapters: Collection<Double>, entryChapters: List<Chapter>): Double? {
    val entryChapter = entryChapters
        .filter { it.read && it.isRecognizedNumber }
        .maxOfOrNull { it.chapterNumber }
    return furthestChapter(trackerChapters + listOfNotNull(entryChapter))
}

/** What opening a linked page does to its chapters. */
sealed interface OpeningOutcome {

    data object Nothing : OpeningOutcome

    data class Mark(val chapters: List<Chapter>) : OpeningOutcome

    /**
     * The page's highest chapter is below your progress. It may only be behind or may number its chapters anew, such
     * as by season, and nothing tells those apart, so nothing is marked.
     */
    data class PageBehind(val pageMax: Double, val progress: Double) : OpeningOutcome
}

fun openingOutcome(progress: Double?, pageChapters: List<Chapter>): OpeningOutcome {
    if (progress == null) return OpeningOutcome.Nothing
    val pageMax = pageChapters
        .filter { it.isRecognizedNumber }
        .maxOfOrNull { it.chapterNumber }
        ?: return OpeningOutcome.Nothing
    if (pageMax < progress) return OpeningOutcome.PageBehind(pageMax, progress)

    val chaptersToMark = chaptersReadUpTo(pageChapters, progress)
    return if (chaptersToMark.isEmpty()) OpeningOutcome.Nothing else OpeningOutcome.Mark(chaptersToMark)
}

/** The unread chapters to mark read up to [number]; chapters without a recognised number are never marked. */
fun chaptersReadUpTo(chapters: List<Chapter>, number: Double): List<Chapter> {
    return chapters.filter { !it.read && it.isRecognizedNumber && it.chapterNumber <= number }
}
