package eu.kanade.tachiyomi.data.backup.models

import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoNumber
import minfus.linked.LinkedPage
import minfus.linked.PageRef
import minfus.linked.RefusedPage
import minfus.linked.WorkLinks

/** The pages linked to library works and those refused for them. */
@Serializable
data class BackupWorkLinks(
    @ProtoNumber(1) val linked: List<BackupLinkedPage> = emptyList(),
    @ProtoNumber(2) val refused: List<BackupRefusedPage> = emptyList(),
) {
    fun toWorkLinks() = WorkLinks(
        linked = linked.map { LinkedPage(it.page.toPageRef(), it.title, it.work.toPageRef()) },
        refused = refused.map { RefusedPage(it.page.toPageRef(), it.work.toPageRef()) }.toSet(),
    )
}

@Serializable
data class BackupLinkedPage(
    @ProtoNumber(1) val page: BackupPageRef,
    @ProtoNumber(2) val title: String,
    @ProtoNumber(3) val work: BackupPageRef,
)

@Serializable
data class BackupRefusedPage(
    @ProtoNumber(1) val page: BackupPageRef,
    @ProtoNumber(2) val work: BackupPageRef,
)

@Serializable
data class BackupPageRef(
    @ProtoNumber(1) val sourceId: Long,
    @ProtoNumber(2) val url: String,
) {
    fun toPageRef() = PageRef(sourceId, url)
}

fun WorkLinks.toBackupWorkLinks() = BackupWorkLinks(
    linked = linked.map { BackupLinkedPage(it.page.toBackupPageRef(), it.title, it.work.toBackupPageRef()) },
    refused = refused.map { BackupRefusedPage(it.page.toBackupPageRef(), it.work.toBackupPageRef()) },
)

private fun PageRef.toBackupPageRef() = BackupPageRef(sourceId, url)
