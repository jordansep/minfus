package minfus.linked

import eu.kanade.tachiyomi.data.backup.models.toBackupWorkLinks
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import kotlin.time.Instant

class DuplicateWorksTest {

    /** An entry saved in the order of its id. */
    private fun entry(id: Long, vararg titles: String, aniList: Long? = null, myAnimeList: Long? = null) = TitleEntry(
        mangaId = id,
        page = PageRef(sourceId = id, url = "/$id"),
        title = titles.first(),
        titles = titles.toList(),
        chapter = null,
        remoteIds = listOfNotNull(aniList?.let { ANILIST_ID to it }, myAnimeList?.let { MYANIMELIST_ID to it }).toMap(),
        savedAt = Instant.fromEpochSeconds(id),
    )

    private fun groupIds(vararg entries: TitleEntry, links: WorkLinks = WorkLinks.EMPTY): List<List<Long>> {
        return duplicateGroups(TitleMatcher(entries.toList()), links).map { group -> group.map { it.mangaId } }
    }

    @Test
    fun `different titles with the same tracker id are the same work`() {
        groupIds(entry(1, "Solo Leveling", aniList = 5), entry(2, "Na Honjaman", aniList = 5)) shouldBe
            listOf(listOf(1L, 2L))
        groupIds(entry(1, "Solo Leveling", myAnimeList = 5), entry(2, "Na Honjaman", myAnimeList = 5)) shouldBe
            listOf(listOf(1L, 2L))
    }

    @Test
    fun `the same id on different trackers isn't the same work`() {
        groupIds(entry(1, "Solo Leveling", aniList = 5), entry(2, "Bleach", myAnimeList = 5)).shouldBeEmpty()
    }

    @Test
    fun `a title that is another's alternative title is the same work`() {
        groupIds(entry(1, "Solo Leveling"), entry(2, "Na Honjaman", "Solo Leveling")) shouldBe listOf(listOf(1L, 2L))
    }

    @Test
    fun `titles differing in case, accents or signs, and short ones, are the same work`() {
        groupIds(entry(1, "Pokémon: Adventures!"), entry(2, "POKEMON ADVENTURES")) shouldBe listOf(listOf(1L, 2L))
        groupIds(entry(1, "BJ"), entry(2, "bj")) shouldBe listOf(listOf(1L, 2L))
    }

    @Test
    fun `a sequel with a similar title isn't the same work`() {
        groupIds(entry(1, "Solo Leveling"), entry(2, "Solo Leveling Ragnarok")).shouldBeEmpty()
    }

    @Test
    fun `titles made only of signs match nothing`() {
        groupIds(entry(1, "!!!"), entry(2, "???")).shouldBeEmpty()
    }

    @Test
    fun `the same title with different ids on a tracker isn't the same work`() {
        groupIds(entry(1, "Solo", aniList = 5), entry(2, "Solo", aniList = 6)).shouldBeEmpty()
        groupIds(
            entry(1, "Solo", aniList = 5, myAnimeList = 7),
            entry(2, "Solo", aniList = 5, myAnimeList = 8),
        ).shouldBeEmpty()
    }

    @Test
    fun `an entry matching two that conflict joins the one saved first`() {
        val withoutIds = entry(3, "Second", "First")

        groupIds(entry(1, "First", aniList = 5), entry(2, "Second", aniList = 6), withoutIds) shouldBe
            listOf(listOf(1L, 3L))
    }

    @Test
    fun `answering that they aren't the same offers the other match`() {
        val first = entry(1, "First", aniList = 5)
        val second = entry(2, "Second", aniList = 6)
        val withoutIds = entry(3, "Second", "First")
        val links = WorkLinks.EMPTY.refuseEachOther(listOf(first.page, withoutIds.page))

        groupIds(first, second, withoutIds, links = links) shouldBe listOf(listOf(2L, 3L))
    }

    @Test
    fun `a refused pair is never in one group, not even through a third`() {
        val first = entry(1, "Solo")
        val second = entry(2, "Solo")
        val third = entry(3, "Solo")

        groupIds(first, second, links = WorkLinks.EMPTY.refuse(first.page, second.page)).shouldBeEmpty()
        groupIds(first, second, links = WorkLinks.EMPTY.refuse(second.page, first.page)).shouldBeEmpty()
        groupIds(first, second, third, links = WorkLinks.EMPTY.refuse(third.page, second.page)) shouldBe
            listOf(listOf(1L, 2L))
    }

    @Test
    fun `answering on a group of three refuses every pair`() {
        val entries = arrayOf(entry(1, "Solo"), entry(2, "Solo"), entry(3, "Solo"))
        val links = WorkLinks.EMPTY.refuseEachOther(entries.map { it.page })

        groupIds(*entries, links = links).shouldBeEmpty()
    }

    @Test
    fun `works answered as not the same aren't offered after restoring a backup on a new phone`() {
        val first = entry(1, "Solo")
        val second = entry(2, "Solo")
        val works = listOf(first.page, second.page)
        val backup = WorkLinks.EMPTY.refuseEachOther(works).toBackupWorkLinks()

        val restoredLinks = WorkLinks.EMPTY.addBackup(backup.toWorkLinks(), libraryWorks = works.toSet())

        groupIds(first, second) shouldBe listOf(listOf(1L, 2L))
        groupIds(first, second, links = restoredLinks).shouldBeEmpty()
    }

    @Test
    fun `sharing an id counts before sharing a title`() {
        groupIds(
            entry(1, "Solo", myAnimeList = 7),
            entry(2, "Solo", aniList = 5),
            entry(3, "Other", aniList = 5, myAnimeList = 8),
        ) shouldBe listOf(listOf(2L, 3L))
    }

    @Test
    fun `three entries make one group and separate works make separate ones`() {
        groupIds(
            entry(1, "Solo", aniList = 5),
            entry(2, "Bleach"),
            entry(3, "Na Honjaman", aniList = 5),
            entry(4, "Bleach"),
            entry(5, "Na Honjaman"),
        ) shouldBe listOf(listOf(1L, 3L, 5L), listOf(2L, 4L))
    }

    @Test
    fun `the highest chapter is proposed and a tie goes to the one saved first`() {
        val first = entry(1, "Solo")
        val second = entry(2, "Solo")

        proposedWork(mapOf(first to 60.0, second to 63.0)) shouldBe second
        proposedWork(mapOf(second to 63.0, first to 63.0)) shouldBe first
    }

    @Test
    fun `an entry without numbered chapters is never proposed over one with them`() {
        val first = entry(1, "Solo")
        val second = entry(2, "Solo")

        proposedWork(mapOf(first to null, second to 0.0)) shouldBe second
        proposedWork(mapOf(second to null, first to null)) shouldBe first
    }

    @Test
    fun `nothing is offered until the links are read`() = runTest {
        val links = MutableStateFlow<WorkLinks?>(null)
        val duplicateWorks = DuplicateWorks(
            scope = backgroundScope,
            titleIndex = mockk {
                every { matcher } returns MutableStateFlow(TitleMatcher(listOf(entry(1, "Solo"), entry(2, "Solo"))))
            },
            linkStore = mockk { every { this@mockk.links } returns links },
        )
        backgroundScope.launch { duplicateWorks.groups.collect {} }
        testScheduler.advanceUntilIdle()

        duplicateWorks.groups.value shouldBe null
        links.value = WorkLinks.EMPTY
        duplicateWorks.groups.filterNotNull().first().size shouldBe 1
    }

    private companion object {
        const val MYANIMELIST_ID = 1L
        const val ANILIST_ID = 2L
    }
}
