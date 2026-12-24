package minfus.linked

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import dev.icerock.moko.resources.StringResource
import mihon.app.di.appGraph
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.MangaStatus
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

/** What the trackers say about [manga], kept up to date with the library, the links and the saved lists. */
@Composable
fun rememberTrackerStatus(manga: Manga): TrackerStatus? {
    val context = LocalContext.current
    val titleIndex = remember { context.appGraph.titleIndex }
    val linkStore = remember { context.appGraph.linkStore }
    val trackerListStore = remember { context.appGraph.trackerListStore }
    val matcher by titleIndex.matcher.collectAsState()
    val links by linkStore.links.collectAsState()
    val listedStatuses by trackerListStore.listedStatuses.collectAsState()
    return remember(manga, matcher, links, listedStatuses) {
        links?.let { trackerStatusOf(manga, matcher, it, listedStatuses) }
    }
}

@Composable
fun trackerStatusText(status: TrackerStatus): String = when (status) {
    is TrackerStatus.Agreed -> stringResource(status.status.label)
    is TrackerStatus.Differing -> stringResource(
        MR.strings.publication_status_differing,
        stringResource(status.aniList.label),
        stringResource(status.myAnimeList.label),
    )
}

private val PublicationStatus.label: StringResource
    get() = when (this) {
        PublicationStatus.Ongoing -> MR.strings.publication_status_ongoing
        PublicationStatus.OnHiatus -> MR.strings.publication_status_on_hiatus
        PublicationStatus.Finished -> MR.strings.publication_status_finished
        PublicationStatus.Cancelled -> MR.strings.publication_status_cancelled
        PublicationStatus.Upcoming -> MR.strings.publication_status_upcoming
    }

/** The status Mihon uses for the same thing, whose icon is shown. */
fun PublicationStatus.toMangaStatus(): MangaStatus = when (this) {
    PublicationStatus.Ongoing -> MangaStatus.Ongoing
    PublicationStatus.OnHiatus -> MangaStatus.OnHiatus
    PublicationStatus.Finished -> MangaStatus.PublishingFinished
    PublicationStatus.Cancelled -> MangaStatus.Cancelled
    PublicationStatus.Upcoming -> MangaStatus.Upcoming
}
