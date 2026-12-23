package minfus.challenge

import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import tachiyomi.core.common.preference.PreferenceStore

class PendingChallengesTest {

    private val pendingChallenges = PendingChallenges(InMemoryPreferenceStore(), Json)

    private fun challenge(sourceId: Long, vararg mangaIds: Long) =
        PendingChallenge(sourceId, url = "https://$sourceId.com", mangaIds = mangaIds.toSet())

    @Test
    fun `nothing is pending before an update`() {
        pendingChallenges.get().shouldBeEmpty()
    }

    @Test
    fun `an update keeps the challenges it finds`() {
        val pending = pendingChallenges.record(updatedSources = setOf(1, 2), found = listOf(challenge(1, 10, 11)))

        pending shouldBe listOf(challenge(1, 10, 11))
        pendingChallenges.get() shouldBe pending
    }

    @Test
    fun `an update that goes through settles its source alone`() {
        pendingAfterUpdate(
            pending = listOf(challenge(1, 10), challenge(2, 20)),
            updatedSources = setOf(1),
            found = emptyList(),
        ) shouldBe listOf(challenge(2, 20))
    }

    @Test
    fun `retrying a source whose works all left the library settles it`() {
        val _ = pendingChallenges.record(updatedSources = setOf(1), found = listOf(challenge(1, 10)))

        pendingChallenges.record(updatedSources = setOf(1), found = emptyList()).shouldBeEmpty()
    }

    @Test
    fun `a source is never pending twice`() {
        pendingAfterUpdate(
            pending = listOf(challenge(1, 10)),
            updatedSources = emptySet(),
            found = listOf(challenge(1, 10)),
        ) shouldBe listOf(challenge(1, 10))
    }

    @Test
    fun `a damaged record counts as nothing pending`() {
        val deserializer = slot<(String) -> List<PendingChallenge>>()
        val store = mockk<PreferenceStore> {
            every {
                getObjectFromString(any(), any<List<PendingChallenge>>(), any(), capture(deserializer))
            } returns mockk()
        }
        val _ = PendingChallenges(store, Json)

        deserializer.captured("{not json").shouldBeEmpty()
        deserializer.captured("""[{"sourceId":1,"url":"u","mangaIds":[2]}]""") shouldBe
            listOf(PendingChallenge(1, "u", setOf(2)))
    }

    @Test
    fun `a source challenged again keeps the works it left out before`() {
        pendingAfterUpdate(
            pending = listOf(challenge(1, 10)),
            updatedSources = setOf(1),
            found = listOf(challenge(1, 11)),
        ) shouldBe listOf(challenge(1, 10, 11))
    }
}
