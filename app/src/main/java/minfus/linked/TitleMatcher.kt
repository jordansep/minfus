package minfus.linked

import java.text.Normalizer
import java.util.Locale
import kotlin.time.Instant

// Only the accents Latin scripts use: stripping every mark would merge kana with and without their voicing marks
private val COMBINING_DIACRITICS = Regex("[\\u0300-\\u036F]+")
private val NON_ALPHANUMERIC = Regex("[^\\p{L}\\p{N}]+")

// Acronyms and other short titles are shared by too many works to trust on their own
private const val MIN_FIRM_KEY_CHARS = 5

private const val MIN_WORD_OVERLAP = 0.9
private const val MIN_CONTAINED_WORDS = 3

/** Folds case, accents, punctuation and repeated spaces away, so titles differing only in those compare equal. */
fun normalizeTitle(title: String): String {
    val withoutAccents = Normalizer.normalize(title, Normalizer.Form.NFKD).replace(COMBINING_DIACRITICS, "")
    // Recomposing turns Hangul jamo back into syllables and voiced kana back into one letter, so each counts once
    return Normalizer.normalize(withoutAccents, Normalizer.Form.NFC)
        .lowercase(Locale.ROOT)
        .replace(NON_ALPHANUMERIC, " ")
        .trim()
}

/** The furthest chapter read across a work's trackers, or null when none of them has progress. */
fun furthestChapter(chaptersRead: Collection<Double>): Double? {
    return chaptersRead.maxOrNull()?.takeIf { it > 0.0 }
}

/**
 * A library work: the page it was saved from, every title it's known by, the chapter its trackers say was read, its
 * AniList and MyAnimeList ids by tracker, and when it was saved.
 */
data class TitleEntry(
    val mangaId: Long,
    val page: PageRef,
    val title: String,
    val titles: Collection<String>,
    val chapter: Double?,
    val remoteIds: Map<Long, Long>,
    val savedAt: Instant,
)

sealed interface TitleMatch {

    /** A match with a library work. */
    sealed interface InLibrary : TitleMatch {
        val mangaId: Long
    }

    /** The title belongs to this work alone and is long enough to trust. */
    data class Exact(override val mangaId: Long, val chapter: Double?) : InLibrary

    /** The title is shared, short or only similar, so the work has to be opened to confirm it. */
    data class Possible(override val mangaId: Long) : InLibrary

    /** A work of your lists that isn't in the library; [isFirm] tells what [Exact] and [Possible] do. */
    data class Followed(val work: FollowedWork, val isFirm: Boolean) : TitleMatch
}

/**
 * Matches a title seen in any extension against the titles of the library works and of the [followedWorks] outside the
 * library, without any I/O.
 */
class TitleMatcher(val entries: List<TitleEntry>, val followedWorks: List<FollowedWork> = emptyList()) {

    private val libraryTitles = TitleLookup(entries.map { it.mangaId to it.titles })

    private val followedTitles = TitleLookup(followedWorks.map { it to it.titles })

    /** The works known by each normalized title. */
    val mangaIdsByKey: Map<String, Set<Long>> get() = libraryTitles.worksByKey

    private val entriesByMangaId: Map<Long, TitleEntry> = entries.associateBy { it.mangaId }

    private val entriesByPage: Map<PageRef, TitleEntry> = entries.associateBy { it.page }

    /** The library work saved from [page], if any. */
    fun entry(page: PageRef): TitleEntry? = entriesByPage[page]

    /** The library work [match] points to, which this matcher always knows since it made the match. */
    fun workOf(match: TitleMatch.InLibrary): TitleEntry = entriesByMangaId.getValue(match.mangaId)

    fun match(title: String): TitleMatch.InLibrary? {
        val (mangaId, isFirm) = libraryTitles.find(title) ?: return null
        return if (isFirm) {
            TitleMatch.Exact(mangaId, entriesByMangaId.getValue(mangaId).chapter)
        } else {
            TitleMatch.Possible(mangaId)
        }
    }

    fun matchFollowed(title: String): TitleMatch.Followed? {
        val (work, isFirm) = followedTitles.find(title) ?: return null
        return TitleMatch.Followed(work, isFirm)
    }

    companion object {
        val EMPTY = TitleMatcher(emptyList())
    }
}

/** Finds works by any of their titles, despite small differences. */
private class TitleLookup<W : Any>(titlesByWork: List<Pair<W, Collection<String>>>) {

    /** The works known by each normalized title. */
    val worksByKey: Map<String, Set<W>> = titlesByWork
        .flatMap { (work, titles) -> titles.map { title -> normalizeTitle(title) to work } }
        .filter { (key, _) -> key.isNotEmpty() }
        .groupBy(keySelector = { it.first }, valueTransform = { it.second })
        .mapValues { (_, works) -> works.toSet() }

    // Similar titles always share a word. Your lists can hold tens of thousands of titles, too many to compare with
    // each item that scrolls into view
    private val keysByWord: Map<String, List<TitleKey>> = worksByKey.keys
        .mapIndexed { position, key -> TitleKey(position, key, words = key.split(' ').toSet()) }
        .flatMap { titleKey -> titleKey.words.map { word -> word to titleKey } }
        .groupBy(keySelector = { it.first }, valueTransform = { it.second })

    /** The first work [title] matches, and whether the title belongs to it alone and is long enough to trust. */
    fun find(title: String): Pair<W, Boolean>? {
        val key = normalizeTitle(title)
        if (key.isEmpty()) return null

        val works = worksByKey[key]
        if (works != null) {
            val isFirm = works.size == 1 && key.count { it != ' ' } >= MIN_FIRM_KEY_CHARS
            return works.first() to isFirm
        }

        val words = key.split(' ').toSet()
        val similarKey = words
            .flatMapTo(mutableSetOf()) { word -> keysByWord[word].orEmpty() }
            .filter { isSimilar(key, words, it.text, it.words) }
            .minByOrNull { it.position }
            ?: return null
        return worksByKey.getValue(similarKey.text).first() to false
    }

    private fun isSimilar(key: String, words: Set<String>, indexedKey: String, indexedWords: Set<String>): Boolean {
        return sharesNearlyAllWords(words, indexedWords) || containsTheOther(key, indexedKey)
    }

    private fun sharesNearlyAllWords(words: Set<String>, otherWords: Set<String>): Boolean {
        // The overlap can't reach the bar when one side has far more words, which spares counting them
        val sizeRatio = minOf(words.size, otherWords.size).toDouble() / maxOf(words.size, otherWords.size)
        if (sizeRatio < MIN_WORD_OVERLAP) return false

        val sharedWords = words.count { it in otherWords }
        val allWords = words.size + otherWords.size - sharedWords
        return sharedWords.toDouble() / allWords >= MIN_WORD_OVERLAP
    }

    private fun containsTheOther(key: String, otherKey: String): Boolean {
        val (shorterKey, longerKey) = if (key.length <= otherKey.length) key to otherKey else otherKey to key
        val shorterKeyWords = shorterKey.count { it == ' ' } + 1
        // The padded check keeps the match to whole words; the plain one first skips building strings on a miss
        return shorterKeyWords >= MIN_CONTAINED_WORDS &&
            longerKey.contains(shorterKey) &&
            " $longerKey ".contains(" $shorterKey ")
    }

    private class TitleKey(val position: Int, val text: String, val words: Set<String>)
}
