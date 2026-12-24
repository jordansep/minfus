package minfus.linked

import eu.kanade.tachiyomi.data.track.anilist.Anilist
import eu.kanade.tachiyomi.data.track.anilist.AnilistApi
import eu.kanade.tachiyomi.data.track.anilist.AnilistInterceptor
import eu.kanade.tachiyomi.data.track.myanimelist.MyAnimeList
import eu.kanade.tachiyomi.data.track.myanimelist.MyAnimeListApi
import eu.kanade.tachiyomi.data.track.myanimelist.MyAnimeListInterceptor
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.jupiter.api.Test

class TrackerListRequestsTest {

    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    private val requests = mutableListOf<Request>()

    /** Answers each request with the next of [bodies], and with an error once they run out. */
    private fun clientAnswering(vararg bodies: String): OkHttpClient {
        return OkHttpClient.Builder()
            .addInterceptor { chain ->
                val body = bodies.getOrNull(requests.size)
                requests += chain.request()
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(if (body != null) 200 else 500)
                    .message("")
                    .body(body.orEmpty().toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()
    }

    private fun aniListApi(vararg bodies: String) =
        AnilistApi(Anilist.ID, clientAnswering(*bodies), mockk<AnilistInterceptor>())

    private fun myAnimeListApi(vararg bodies: String) =
        MyAnimeListApi(MyAnimeList.ID, clientAnswering(*bodies), mockk<MyAnimeListInterceptor>(), json)

    private fun aniListChunk(hasNextChunk: Boolean, vararg lists: List<String>): String {
        val listsJson = lists.joinToString { entries -> """{"__typename":"MediaListGroup","entries":$entries}""" }
        return """{"data":{"MediaListCollection":{"hasNextChunk":$hasNextChunk,"lists":[$listsJson]}}}"""
    }

    private fun aniListEntry(
        id: Int,
        status: String = "CURRENT",
        isPrivate: Boolean = false,
        publicationStatus: String? = null,
    ) = """
        {
          "id": ${id + 1000}, "status": "$status", "scoreRaw": 80, "progress": 57, "private": $isPrivate,
          "startedAt": {"year": 2020, "month": 5, "day": null}, "completedAt": null,
          "media": {
            "id": $id, "idMal": 5, "format": "MANGA", "status": ${publicationStatus.toJson()}, "chapters": null, "synonyms": ["Other $id"],
            "title": {"romaji": "Romaji $id", "english": null, "native": "Native $id", "userPreferred": "Work $id"},
            "startDate": {"year": 1998},
            "staff": {"edges": [
              {"role": "Story & Art",
               "node": {"name": {"full": "Kim Dan", "native": null, "userPreferred": "Kim Dan", "alternative": []}}},
              {"role": "Touch-up Art & Lettering (English)",
               "node": {"name": {"full": "Letterer", "native": null, "userPreferred": null, "alternative": null}}}
            ]}
          }
        }
    """

    private fun String?.toJson() = if (this == null) "null" else "\"$this\""

    private fun myAnimeListPage(ids: IntRange, hasNext: Boolean): String {
        val entries = ids.joinToString { id ->
            """
            {
              "node": {
                "id": $id, "title": "Work $id", "num_chapters": 0, "media_type": "manhwa", "start_date": "1998-09",
                "alternative_titles": {"synonyms": ["Other $id"], "en": "", "ja": "Native $id"},
                "authors": [{"node": {"id": 1, "first_name": "Dan", "last_name": "Kim"}, "role": "Story & Art"}]
              },
              "list_status": {"status": "dropped", "is_rereading": false, "num_chapters_read": 57, "score": 8}
            }
            """
        }
        val paging = if (hasNext) """{"next": "https://api.myanimelist.net/next"}""" else "{}"
        return """{"data": [$entries], "paging": $paging}"""
    }

    @Test
    fun `an AniList list keeps every part, private works and custom lists, each work once`() = runTest {
        val works = aniListApi(
            aniListChunk(
                hasNextChunk = true,
                listOf(aniListEntry(1), aniListEntry(2, isPrivate = true)),
                listOf(aniListEntry(1), aniListEntry(3)),
            ),
            aniListChunk(hasNextChunk = false, listOf(aniListEntry(4, status = "PAUSED"))),
        ).getListedWorks(userId = 7)

        works.map { it.track.remoteId } shouldBe listOf(1L, 2L, 3L, 4L)
        works.map { it.track.private } shouldBe listOf(false, true, false, false)
        works.map { it.track.isPaused() } shouldBe listOf(false, false, false, true)
        requests.forEach { request ->
            Buffer().also { request.body!!.writeTo(it) }.readUtf8() shouldNotContain "mutation"
        }
    }

    @Test
    fun `an AniList work keeps what tells it apart and your progress`() = runTest {
        val work = aniListApi(aniListChunk(hasNextChunk = false, listOf(aniListEntry(1))))
            .getListedWorks(userId = 7)
            .single()

        work.titles shouldBe listOf("Work 1", "Romaji 1", "Native 1", "Other 1")
        work.originalTitle shouldBe "Native 1"
        work.authors shouldContain "Kim Dan"
        work.authors shouldNotContain "Letterer"
        work.startYear shouldBe 1998
        work.reportedMyAnimeListId shouldBe 5L
        work.track.libraryId shouldBe 1001L
        work.track.lastChapterRead shouldBe 57.0
        work.track.score shouldBe 80.0
        work.track.startDate shouldBe null
    }

    @Test
    fun `an AniList work without a known status is left out of the list`() = runTest {
        val withoutStatus = aniListEntry(2).replace("\"status\": \"CURRENT\"", "\"status\": null")

        val works = aniListApi(
            aniListChunk(
                hasNextChunk = false,
                listOf(aniListEntry(1), withoutStatus, aniListEntry(3, status = "SOMETHING_NEW")),
            ),
        ).getListedWorks(userId = 7)

        works.map { it.track.remoteId } shouldBe listOf(1L)
    }

    @Test
    fun `half an AniList list is no list`() = runTest {
        val api = aniListApi(aniListChunk(hasNextChunk = true, listOf(aniListEntry(1))))

        val _ = shouldThrow<Exception> { val _ = api.getListedWorks(userId = 7) }
    }

    @Test
    fun `an AniList error isn't taken for a work missing from the list`() = runTest {
        val missing = """{"data":{"Page":{"mediaList":[]}}}"""
        val error = """{"errors":[{"message":"Too many requests"}],"data":null}"""

        aniListApi(missing).findListedTrack(remoteId = 1, userId = 7) shouldBe null
        requests.clear()
        val _ = shouldThrow<Exception> { val _ = aniListApi(error).findListedTrack(remoteId = 1, userId = 7) }
    }

    @Test
    fun `a MyAnimeList list keeps every page and asks for adult works`() = runTest {
        val works = myAnimeListApi(
            myAnimeListPage(1..250, hasNext = true),
            myAnimeListPage(251..260, hasNext = false),
        ).getListedWorks()

        works.map { it.track.remoteId } shouldBe (1L..260L).toList()
        requests.map { it.method } shouldBe listOf("GET", "GET")
        requests.map { it.url.queryParameter("offset") } shouldBe listOf("0", "250")
        requests.map { it.url.queryParameter("nsfw") } shouldBe listOf("true", "true")

        val work = works.last()
        work.titles shouldContain "Other 260"
        work.originalTitle shouldBe "Native 260"
        work.authors shouldBe listOf("Dan Kim")
        work.startYear shouldBe 1998
        work.track.status shouldBe MyAnimeList.DROPPED
        work.track.lastChapterRead shouldBe 57.0
    }

    @Test
    fun `half a MyAnimeList list is no list`() = runTest {
        val api = myAnimeListApi(myAnimeListPage(1..250, hasNext = true))

        val _ = shouldThrow<Exception> { val _ = api.getListedWorks() }
    }

    @Test
    fun `every AniList publication status is read, and an unknown one doesn't lose the work`() = runTest {
        val expectedStatuses = mapOf(
            "RELEASING" to PublicationStatus.Ongoing,
            "HIATUS" to PublicationStatus.OnHiatus,
            "FINISHED" to PublicationStatus.Finished,
            "CANCELLED" to PublicationStatus.Cancelled,
            "NOT_YET_RELEASED" to PublicationStatus.Upcoming,
            "SOMETHING_NEW" to null,
            null to null,
        )
        val entries = expectedStatuses.keys.mapIndexed { id, status -> aniListEntry(id, publicationStatus = status) }

        val works = aniListApi(aniListChunk(hasNextChunk = false, entries)).getListedWorks(userId = 7)

        works.map { it.publicationStatus } shouldBe expectedStatuses.values.toList()
        val query = Buffer().also { requests.single().body!!.writeTo(it) }.readUtf8()
        // The query asks for the entry's own status too
        Regex("\\bstatus\\b").findAll(query).count() shouldBe 2
    }

    @Test
    fun `every MyAnimeList publication status is read, and an unknown one doesn't lose the work`() = runTest {
        val expectedStatuses = mapOf(
            "\"status\": \"currently_publishing\"," to PublicationStatus.Ongoing,
            "\"status\": \"on_hiatus\"," to PublicationStatus.OnHiatus,
            "\"status\": \"finished\"," to PublicationStatus.Finished,
            "\"status\": \"discontinued\"," to PublicationStatus.Cancelled,
            "\"status\": \"not_yet_published\"," to PublicationStatus.Upcoming,
            "\"status\": \"something_new\"," to null,
            "\"status\": null," to null,
            "" to null,
        )

        expectedStatuses.forEach { (statusField, expectedStatus) ->
            requests.clear()
            val body = myAnimeListPage(
                1..1,
                hasNext = false,
            ).replace("\"num_chapters\"", "$statusField\"num_chapters\"")

            myAnimeListApi(body).getListedWorks().single().publicationStatus shouldBe expectedStatus
            requests.single().url.queryParameter("fields")!!.split(",") shouldContain "status"
        }
    }
}
