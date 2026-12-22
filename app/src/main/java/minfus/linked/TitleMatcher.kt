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
    val mangaId: Long

    /** The title belongs to this work alone and is long enough to trust. */
    data class Exact(override val mangaId: Long, val chapter: Double?) : TitleMatch

    /** The title is shared, short or only similar, so the work has to be opened to confirm it. */
    data class Possible(override val mangaId: Long) : TitleMatch
}

/** Matches a title seen in any extension against the titles of the library works, without any I/O. */
class TitleMatcher(val entries: List<TitleEntry>) {

    /** The works known by each normalized title. */
    val mangaIdsByKey: Map<String, Set<Long>> = entries
        .flatMap { entry -> entry.titles.map { title -> normalizeTitle(title) to entry.mangaId } }
        .filter { (key, _) -> key.isNotEmpty() }
        .groupBy(keySelector = { it.first }, valueTransform = { it.second })
        .mapValues { (_, mangaIds) -> mangaIds.toSet() }

    private val wordsByKey: Map<String, Set<String>> = mangaIdsByKey.keys.associateWith { it.split(' ').toSet() }

    private val entriesByMangaId: Map<Long, TitleEntry> = entries.associateBy { it.mangaId }

    private val entriesByPage: Map<PageRef, TitleEntry> = entries.associateBy { it.page }

    /** The library work saved from [page], if any. */
    fun entry(page: PageRef): TitleEntry? = entriesByPage[page]

    /** The library work [match] points to, which this matcher always knows since it made the match. */
    fun workOf(match: TitleMatch): TitleEntry = entriesByMangaId.getValue(match.mangaId)

    fun match(title: String): TitleMatch? {
        val key = normalizeTitle(title)
        if (key.isEmpty()) return null

        val mangaIds = mangaIdsByKey[key]
        if (mangaIds != null) {
            val mangaId = mangaIds.first()
            val isFirm = mangaIds.size == 1 && key.count { it != ' ' } >= MIN_FIRM_KEY_CHARS
            return if (isFirm) {
                TitleMatch.Exact(mangaId, entriesByMangaId.getValue(mangaId).chapter)
            } else {
                TitleMatch.Possible(mangaId)
            }
        }

        val words = key.split(' ').toSet()
        val similarKey = wordsByKey.entries
            .firstOrNull { (indexedKey, indexedWords) -> isSimilar(key, words, indexedKey, indexedWords) }
            ?.key
            ?: return null
        return TitleMatch.Possible(mangaIdsByKey.getValue(similarKey).first())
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

    companion object {
        val EMPTY = TitleMatcher(emptyList())
    }
}
