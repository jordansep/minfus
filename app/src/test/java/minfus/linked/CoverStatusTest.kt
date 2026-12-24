package minfus.linked

import eu.kanade.tachiyomi.data.track.anilist.Anilist
import eu.kanade.tachiyomi.data.track.myanimelist.MyAnimeList
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.domain.track.interactor.GetTracksPerManga
import tachiyomi.domain.track.model.Track

class CoverStatusTest {

    private fun onAniList(
        status: PublicationStatus?,
        chapter: Double = 0.0,
        total: Long = 0,
        listStatus: Long = Anilist.READING,
        id: Long = 1,
    ) = aniListWork(
        id,
        "Solo Leveling",
        chapter = chapter,
        totalChapters = total,
        status = listStatus,
        myAnimeListId = 5,
        publicationStatus = status,
    )

    private fun onMyAnimeList(
        status: PublicationStatus?,
        chapter: Double = 0.0,
        total: Long = 0,
        listStatus: Long = MyAnimeList.READING,
    ) = myAnimeListWork(
        5,
        "Solo Leveling",
        chapter = chapter,
        totalChapters = total,
        status = listStatus,
        publicationStatus = status,
    )

    /** The status of a work tracked on every list that has it, exactly as each list has it. */
    private fun statusOf(vararg listedWorks: ListedWork): CoverStatus? {
        return statusOf(tracks = listedWorks.map { it.track }, *listedWorks)
    }

    private fun statusOf(tracks: List<Track>, vararg listedWorks: ListedWork): CoverStatus? {
        return coverStatusOf(tracks, ListedStatuses(listedWorks.toList()))
    }

    @Test
    fun `a work on hiatus has its dot whatever your chapter, even paused or given by one tracker`() {
        val hiatus = PublicationStatus.OnHiatus

        statusOf(onAniList(hiatus, chapter = 3.0), onMyAnimeList(hiatus, chapter = 3.0)) shouldBe CoverStatus.OnHiatus
        statusOf(onAniList(hiatus, chapter = 3.0), onMyAnimeList(null)) shouldBe CoverStatus.OnHiatus
        statusOf(onMyAnimeList(hiatus, chapter = 3.0)) shouldBe CoverStatus.OnHiatus
        statusOf(onAniList(hiatus, listStatus = Anilist.ON_HOLD)) shouldBe CoverStatus.OnHiatus
    }

    @Test
    fun `a cancelled work has its dot unread or read up to the total`() {
        val cancelled = PublicationStatus.Cancelled

        statusOf(onAniList(cancelled, total = 100)) shouldBe CoverStatus.Cancelled
        statusOf(onAniList(cancelled, chapter = 100.0, total = 100)) shouldBe CoverStatus.Cancelled
    }

    @Test
    fun `a finished work has its dot once your chapter reaches the total`() {
        val finished = PublicationStatus.Finished

        statusOf(onAniList(finished, chapter = 80.0, total = 100)) shouldBe null
        statusOf(onAniList(finished, chapter = 100.0, total = 100)) shouldBe CoverStatus.Finished
        statusOf(onAniList(finished, chapter = 101.0, total = 100)) shouldBe CoverStatus.Finished
        statusOf(onMyAnimeList(finished, chapter = 100.0, total = 100)) shouldBe CoverStatus.Finished
    }

    @Test
    fun `reading it all on one tracker is enough, by that tracker's own total`() {
        val finished = PublicationStatus.Finished

        statusOf(
            onAniList(finished, chapter = 100.0, total = 100),
            onMyAnimeList(finished, chapter = 80.0, total = 102),
        ) shouldBe CoverStatus.Finished
        statusOf(
            onAniList(finished, chapter = 100.0, total = 0),
            onMyAnimeList(finished, chapter = 80.0, total = 100),
        ) shouldBe null
    }

    @Test
    fun `the total is the list's, or the track's when the list has none`() {
        val listed = onAniList(PublicationStatus.Finished, total = 0)
        val track = listed.track.copy(lastChapterRead = 100.0)

        statusOf(listOf(track), listed) shouldBe null
        statusOf(listOf(track.copy(totalChapters = 100)), listed) shouldBe CoverStatus.Finished
        statusOf(
            listOf(track.copy(totalChapters = 100)),
            onAniList(PublicationStatus.Finished, total = 110),
        ) shouldBe null
    }

    @Test
    fun `a finished work you're rereading keeps its dot`() {
        val finished = PublicationStatus.Finished

        statusOf(onAniList(finished, chapter = 5.0, total = 100, listStatus = Anilist.REREADING)) shouldBe
            CoverStatus.Finished
        statusOf(onMyAnimeList(finished, chapter = 5.0, total = 100, listStatus = MyAnimeList.REREADING)) shouldBe
            CoverStatus.Finished
    }

    @Test
    fun `a tracker the work isn't tracked on counts through the work joined with it`() {
        val finished = PublicationStatus.Finished
        val unfinishedOnMyAnimeList = onMyAnimeList(finished, chapter = 80.0, total = 100)
        val tracks = listOf(unfinishedOnMyAnimeList.track)
        val readOnAniList = onAniList(finished, chapter = 100.0, total = 100)

        statusOf(tracks, unfinishedOnMyAnimeList, readOnAniList) shouldBe CoverStatus.Finished
    }

    @Test
    fun `with several works joined all of them must be read`() {
        val finished = PublicationStatus.Finished
        val unfinishedOnMyAnimeList = onMyAnimeList(finished, chapter = 80.0, total = 100)
        val tracks = listOf(unfinishedOnMyAnimeList.track)
        val readOnAniList = onAniList(finished, chapter = 100.0, total = 100)
        val otherVersion = onAniList(finished, chapter = 20.0, total = 50, id = 2)
        val otherVersionRead = onAniList(finished, chapter = 50.0, total = 50, id = 2)

        statusOf(tracks, unfinishedOnMyAnimeList, readOnAniList, otherVersion) shouldBe null
        statusOf(tracks, unfinishedOnMyAnimeList, readOnAniList, otherVersionRead) shouldBe CoverStatus.Finished
    }

    @Test
    fun `on a tracker the work is tracked on, its track counts and not the list's progress`() {
        val listed = onAniList(PublicationStatus.Finished, chapter = 100.0, total = 100)

        statusOf(listOf(listed.track.copy(lastChapterRead = 80.0)), listed) shouldBe null
    }

    @Test
    fun `trackers that differ give no dot`() {
        val ongoing = PublicationStatus.Ongoing

        statusOf(onAniList(PublicationStatus.OnHiatus), onMyAnimeList(ongoing)) shouldBe null
        statusOf(
            onAniList(PublicationStatus.Finished, chapter = 100.0, total = 100),
            onMyAnimeList(ongoing, chapter = 100.0, total = 100),
        ) shouldBe null
    }

    @Test
    fun `an ongoing or upcoming work has no dot`() {
        statusOf(onAniList(PublicationStatus.Ongoing, chapter = 100.0, total = 100)) shouldBe null
        statusOf(onAniList(PublicationStatus.Upcoming)) shouldBe null
    }

    @Test
    fun `a work off your lists or without tracks has no dot`() {
        val cancelled = onAniList(PublicationStatus.Cancelled)

        statusOf(listOf(cancelled.track)) shouldBe null
        statusOf(listOf(cancelled.track.copy(remoteId = 9)), cancelled) shouldBe null
        statusOf(emptyList(), cancelled) shouldBe null
    }

    @Test
    fun `a tracker whose list doesn't have the work doesn't count as read`() {
        val unfinishedOnAniList = onAniList(PublicationStatus.Finished, chapter = 80.0, total = 100)
        val readOffTheList = onMyAnimeList(null, chapter = 100.0, total = 100).track

        statusOf(listOf(unfinishedOnAniList.track, readOffTheList), unfinishedOnAniList) shouldBe null
    }

    @Test
    fun `reading the last chapter and a refreshed list change the dots without a restart`() = runTest {
        val readUpTo99 = onAniList(PublicationStatus.Finished, chapter = 99.0, total = 100)
        val onHiatus = aniListWork(2, "Vagabond", publicationStatus = PublicationStatus.OnHiatus)
        val tracks = MutableStateFlow(mapOf(10L to listOf(readUpTo99.track), 20L to listOf(onHiatus.track)))
        val lists = MutableStateFlow(ListedStatuses(listOf(readUpTo99, onHiatus)))
        val coverStatuses = CoverStatuses(
            getTracksPerManga = mockk<GetTracksPerManga> { every { subscribe() } returns tracks },
            trackerListStore = mockk<TrackerListStore> { every { listedStatuses } returns lists },
        )
        val emissions = Channel<Map<Long, CoverStatus>>(Channel.UNLIMITED)
        val collection = launch { coverStatuses.subscribe().collect { emissions.send(it) } }
        emissions.receive() shouldBe mapOf(20L to CoverStatus.OnHiatus)

        tracks.value += 10L to listOf(readUpTo99.track.copy(lastChapterRead = 100.0))
        emissions.receive() shouldBe mapOf(10L to CoverStatus.Finished, 20L to CoverStatus.OnHiatus)

        lists.value = ListedStatuses(listOf(readUpTo99, onHiatus.copy(publicationStatus = PublicationStatus.Ongoing)))
        emissions.receive() shouldBe mapOf(10L to CoverStatus.Finished)
        collection.cancel()
    }
}
