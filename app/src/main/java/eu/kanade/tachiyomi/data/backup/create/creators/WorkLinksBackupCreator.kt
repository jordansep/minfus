package eu.kanade.tachiyomi.data.backup.create.creators

import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.data.backup.models.BackupWorkLinks
import eu.kanade.tachiyomi.data.backup.models.toBackupWorkLinks
import minfus.linked.LinkStore

@Inject
class WorkLinksBackupCreator(
    private val linkStore: LinkStore,
) {

    /** Null when there's nothing to back up, so the file stays the same as Mihon's. */
    suspend operator fun invoke(): BackupWorkLinks? {
        val workLinks = linkStore.awaitLinks()
        if (workLinks.linked.isEmpty() && workLinks.refused.isEmpty()) return null

        return workLinks.toBackupWorkLinks()
    }
}
