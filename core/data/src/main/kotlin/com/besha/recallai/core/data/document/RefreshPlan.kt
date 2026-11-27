package com.besha.recallai.core.data.document

import com.besha.recallai.core.data.database.DocumentEntity
import com.besha.recallai.core.model.DocumentStatus

internal data class RefreshPlan(
    val upserts: List<DocumentEntity>,
    val deleteIds: List<String>,
)

/**
 * The refresh rule (PLAN §5, "server rows win"), with two exceptions for uploads this device runs:
 * - rows the server doesn't have yet ([DocumentEntity.isLocalOnly]) are kept, not deleted;
 * - while the server still says `uploading`, the local row (live progress, or `failed` after the
 *   worker gave up) is kept, because only this device moves a document out of `uploading`.
 */
internal fun planRefresh(local: List<DocumentEntity>, server: List<DocumentEntity>): RefreshPlan {
    val uploading = DocumentStatus.UPLOADING.wireName
    val serverIds = server.mapTo(HashSet()) { it.id }
    val localById = local.associateBy { it.id }

    val deleteIds = local.filter { it.id !in serverIds && !it.isLocalOnly }.map { it.id }
    val upserts = server.map { row ->
        val mine = localById[row.id]
        if (mine != null && row.status == uploading) {
            row.copy(status = mine.status, progress = mine.progress, error = mine.error)
        } else {
            row
        }
    }
    return RefreshPlan(upserts = upserts, deleteIds = deleteIds)
}

/**
 * One server change (a Realtime update) applied to the cached row: the same "server wins unless it still
 * says uploading" rule as [planRefresh]. Identity and timestamps stay local, because a Realtime record's
 * format may differ from Postgrest's.
 */
internal fun mergeServerChange(local: DocumentEntity, server: DocumentEntity): DocumentEntity {
    if (server.status == DocumentStatus.UPLOADING.wireName) return local
    return local.copy(
        title = server.title,
        pageCount = server.pageCount ?: local.pageCount,
        status = server.status,
        progress = server.progress,
        error = server.error,
        processedPages = server.processedPages,
        summaryJson = server.summaryJson,
        summaryError = server.summaryError,
        chunkCount = server.chunkCount,
        isLocalOnly = false,
    )
}
