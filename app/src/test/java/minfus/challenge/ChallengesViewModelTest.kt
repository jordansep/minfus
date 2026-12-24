package minfus.challenge

import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class ChallengesViewModelTest {

    private fun source(id: Long, isCleared: Boolean = false) =
        ChallengesViewModel.ChallengedSource(id, name = "Source $id", url = "https://$id.com", isCleared = isCleared)

    @Test
    fun `clearing a source goes on with the next one`() {
        val state = ChallengesViewModel.State(sources = listOf(source(1), source(2)))

        state.afterClearing(1).toOpen shouldBe source(2)
    }

    @Test
    fun `clearing a source goes back to one left before it`() {
        val state = ChallengesViewModel.State(sources = listOf(source(1), source(2)))

        state.afterClearing(2).toOpen shouldBe source(1)
    }

    @Test
    fun `clearing the last source opens nothing else`() {
        val state = ChallengesViewModel.State(sources = listOf(source(1, isCleared = true), source(2)))

        state.afterClearing(2).toOpen.shouldBeNull()
    }
}
