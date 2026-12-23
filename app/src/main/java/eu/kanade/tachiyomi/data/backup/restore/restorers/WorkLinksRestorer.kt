package eu.kanade.tachiyomi.data.backup.restore.restorers

import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.data.backup.models.BackupWorkLinks
import minfus.linked.LinkStore
import minfus.linked.toPageRef
import tachiyomi.domain.manga.interactor.GetFavorites

@Inject
class WorkLinksRestorer(
    private val linkStore: LinkStore,
    private val getFavorites: GetFavorites,
) {

    /** Adds the backup's links to the phone's, and returns whether they were saved. */
    suspend operator fun invoke(backupWorkLinks: BackupWorkLinks): Boolean {
        val libraryWorks = getFavorites.await().map { it.toPageRef() }.toSet()
        val linksInBackup = backupWorkLinks.toWorkLinks()
        return linkStore.changeOnceWritten { it.addBackup(linksInBackup, libraryWorks) }
    }
}
