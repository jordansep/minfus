package tachiyomi.data

import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.jupiter.api.Test
import tachiyomi.domain.chapter.model.ChapterStats

class DatabaseAdapterTest {

    @Test
    fun `Memos survive being saved, empty or not`() {
        listOf(JsonObject(emptyMap()), JsonObject(mapOf("key" to JsonPrimitive("value")))).forEach { memo ->
            MemoColumnAdapter.decode(MemoColumnAdapter.encode(memo)) shouldBe memo
        }
    }

    @Test
    fun `Chapter stats survive being saved, empty or not`() {
        listOf(ChapterStats(), ChapterStats(views = 5), ChapterStats(views = 5, likes = 2)).forEach { stats ->
            ChapterStatsColumnAdapter.decode(ChapterStatsColumnAdapter.encode(stats)) shouldBe stats
        }
    }

    @Test
    fun `String lists survive being saved, empty or not`() {
        listOf(emptyList(), listOf(""), listOf("Group", "Other group")).forEach { list ->
            StringListColumnAdapter.decode(StringListColumnAdapter.encode(list)) shouldBe list
        }
    }
}
