package eu.kanade.presentation.manga.components

import eu.kanade.tachiyomi.data.download.model.Download
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class ChapterDownloadIndicatorTest {

    @Test
    fun `A queued chapter waits without an animation`() {
        downloadProgressStyle(Download.State.QUEUE, progress = 0) shouldBe DownloadProgressStyle.WAITING
    }

    @Test
    fun `A chapter paused midway waits without an animation`() {
        downloadProgressStyle(Download.State.QUEUE, progress = 40) shouldBe DownloadProgressStyle.WAITING
    }

    @Test
    fun `A download shows it is starting until it has progress`() {
        downloadProgressStyle(Download.State.DOWNLOADING, progress = 0) shouldBe DownloadProgressStyle.STARTING
        downloadProgressStyle(Download.State.DOWNLOADING, progress = 1) shouldBe DownloadProgressStyle.ADVANCING
        downloadProgressStyle(Download.State.DOWNLOADING, progress = 100) shouldBe DownloadProgressStyle.ADVANCING
    }
}
