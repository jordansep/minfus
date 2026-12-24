package eu.kanade.tachiyomi.data.track.myanimelist.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class MALUserList(
    val data: List<MALUserListEntry>,
    val paging: MALSearchPaging,
)

@Serializable
data class MALUserListEntry(
    val node: MALUserListManga,
    @SerialName("list_status")
    val listStatus: MALListItemStatus,
)

@Serializable
data class MALUserListManga(
    val id: Long,
    val title: String,
    @SerialName("alternative_titles")
    val alternativeTitles: MALAlternativeTitles?,
    @SerialName("num_chapters")
    val numChapters: Long,
    @SerialName("media_type")
    val mediaType: String,
    @SerialName("start_date")
    val startDate: String?,
    val status: String? = null,
    val authors: List<MALAuthorNode> = emptyList(),
)

@Serializable
data class MALTitledManga(
    val title: String,
    @SerialName("alternative_titles")
    val alternativeTitles: MALAlternativeTitles?,
)

@Serializable
data class MALAlternativeTitles(
    val synonyms: List<String>?,
    val en: String?,
    val ja: String?,
)

/** Every title of a work whose main one is [title]. */
fun MALAlternativeTitles?.allWith(title: String): List<String> {
    val mainTitles = listOfNotNull(title, this?.en, this?.ja)
    return (mainTitles + this?.synonyms.orEmpty()).distinct()
}
