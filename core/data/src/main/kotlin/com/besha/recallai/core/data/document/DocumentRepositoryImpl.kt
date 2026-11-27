package com.besha.recallai.core.data.document

import android.database.sqlite.SQLiteFullException
import com.besha.recallai.core.data.database.DocumentDao
import com.besha.recallai.core.data.database.DocumentEntity
import com.besha.recallai.core.data.document.process.ExtractedTextStore
import com.besha.recallai.core.data.log.DataLog
import com.besha.recallai.core.domain.repository.DocumentRepository
import com.besha.recallai.core.domain.util.DataError
import com.besha.recallai.core.domain.util.EmptyResult
import com.besha.recallai.core.domain.util.PdfImportError
import com.besha.recallai.core.domain.util.Result
import com.besha.recallai.core.model.Document
import com.besha.recallai.core.model.DocumentError
import com.besha.recallai.core.model.DocumentStatus
import com.besha.recallai.core.model.StagedPdf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject

internal class DocumentRepositoryImpl @Inject constructor(
    private val dao: DocumentDao,
    private val remote: DocumentRemoteDataSource,
    private val files: PdfFileStore,
    private val workScheduler: DocumentWorkScheduler,
    private val textStore: ExtractedTextStore,
) : DocumentRepository {

    /** Scoped to the signed-in user, so another account's cached rows never show. */
    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeDocuments(): Flow<List<Document>> = remote.userId.flatMapLatest { userId ->
        if (userId == null) flowOf(emptyList())
        else dao.observeForUser(userId).map { rows -> rows.map { it.toDocument() } }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeDocument(id: String): Flow<Document?> = remote.userId.flatMapLatest { userId ->
        if (userId == null) flowOf(null)
        else dao.observeById(id, userId).map { it?.toDocument() }
    }.distinctUntilChanged()

    /**
     * While the signed-in user has a document in progress: catch up once, then apply Realtime updates,
     * with a slow safety poll (Realtime can drop events). If Realtime fails, poll faster instead.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    override suspend fun syncProcessingUpdates() {
        remote.userId.collectLatest { userId ->
            if (userId == null) return@collectLatest
            dao.observeForUser(userId)
                .map { rows -> rows.any { it.status.toDocumentStatus().isInProgress } }
                .distinctUntilChanged()
                .collectLatest { anyInProgress -> if (anyInProgress) followServer(userId) }
        }
    }

    private suspend fun followServer(userId: String) = coroutineScope {
        DataLog.d(DataLog.SYNC, "a document is processing: following the server live")
        refresh()
        val poll = launch {
            while (true) {
                delay(SAFETY_POLL_MILLIS)
                refresh()
            }
        }
        try {
            remote.documentChanges(userId).collect { change ->
                when (change) {
                    is DocumentChange.Updated -> {
                    DataLog.d(DataLog.SYNC, "[${change.row.id}] live: ${change.row.status} ${change.row.progress}%")
                    dao.applyServerChange(change.row.toEntity())
                }
                    DocumentChange.Other -> refresh()
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Realtime unavailable: fall back to polling (PLAN §5).
            DataLog.w(DataLog.SYNC, "Realtime failed, polling every ${FALLBACK_POLL_MILLIS / 1000} s instead", e)
            poll.cancel()
            while (true) {
                delay(FALLBACK_POLL_MILLIS)
                refresh()
            }
        }
    }

    override suspend fun retryProcessing(id: String): EmptyResult<DataError> {
        val local = dao.getById(id) ?: return Result.Error(DataError.Local.NOT_FOUND)
        val hasLocalFile = files.exists(id)
        DataLog.d(DataLog.RETRY, "[$id] retry: local status ${local.status}, localOnly=${local.isLocalOnly}, file=$hasLocalFile")

        val server = if (local.isLocalOnly) {
            null
        } else {
            when (val fetched = remote.fetchDocument(id)) {
                is Result.Error -> return fetched
                is Result.Success -> fetched.data ?: return Result.Error(DataError.Network.NOT_FOUND)
            }
        }

        // The file may never have reached Storage: upload it again when we still have it.
        val uploadUnfinished = server == null ||
            server.status.toDocumentStatus() == DocumentStatus.UPLOADING ||
            server.error.toDocumentError() == DocumentError.UPLOAD_FAILED
        if (uploadUnfinished && hasLocalFile) {
            if (server != null) {
                val reset = remote.updateStatus(id, DocumentStatus.UPLOADING.wireName, progress = 0, error = null)
                if (reset is Result.Error) return reset
            }
            dao.updateStatus(id, DocumentStatus.UPLOADING.wireName, progress = 0, error = null)
            DataLog.d(DataLog.RETRY, "[$id] re-uploading (server status: ${server?.status ?: "no row"})")
            workScheduler.enqueueUploadAndProcess(id, replace = true)
            return Result.Success(Unit)
        }

        // Otherwise re-process from extraction; the worker downloads the file if the local copy is gone.
        remote.resetForProcessing(id).let { if (it is Result.Error) return it }
        remote.deleteChunks(id).let { if (it is Result.Error) return it }
        textStore.delete(id)
        dao.updateProcessing(id, DocumentStatus.EXTRACTING.wireName, progress = 0, processedPages = 0)
        DataLog.d(DataLog.RETRY, "[$id] re-processing from extraction")
        workScheduler.enqueueProcess(id)
        return Result.Success(Unit)
    }

    override suspend fun generateSummary(id: String): EmptyResult<DataError> {
        val local = dao.getById(id) ?: return Result.Error(DataError.Local.NOT_FOUND)
        if (local.status.toDocumentStatus() != DocumentStatus.READY) return Result.Success(Unit) // already busy
        remote.requestSummary(id).let { if (it is Result.Error) return it }
        dao.updateSummaryState(id, DocumentStatus.SUMMARIZING.wireName, progress = 100, summaryError = null)
        DataLog.d(DataLog.PROCESS, "[$id] summary requested")
        workScheduler.enqueueProcess(id)
        return Result.Success(Unit)
    }

    override suspend fun deleteDocument(id: String): EmptyResult<DataError> {
        val local = dao.getById(id) ?: return Result.Success(Unit) // already gone
        if (local.isLocalOnly) {
            // The server may not have it yet: stop the upload first, then remove whatever reached the server.
            workScheduler.cancel(id)
            remote.deletePdf(local.storagePath)
            remote.deleteDocument(id)
        } else {
            // Server first, so a failure (offline) leaves the document and its work untouched. Storage before
            // the row, so a failure never leaves an orphaned file behind a deleted row.
            remote.deletePdf(local.storagePath).let { if (it is Result.Error) return it }
            remote.deleteDocument(id).let { if (it is Result.Error) return it }
            workScheduler.cancel(id)
        }
        dao.deleteById(id)
        files.delete(id)
        textStore.delete(id)
        DataLog.d(DataLog.PROCESS, "[$id] deleted")
        return Result.Success(Unit)
    }

    override suspend fun refresh(): EmptyResult<DataError.Network> {
        val userId = remote.currentUserId() ?: return Result.Error(DataError.Network.UNAUTHORIZED)
        return when (val result = remote.fetchDocuments()) {
            is Result.Error -> result
            is Result.Success -> {
                dao.replaceFromServer(userId, result.data.map { it.toEntity() })
                Result.Success(Unit)
            }
        }
    }

    override suspend fun stagePdf(uri: String, maxBytes: Long): Result<StagedPdf, PdfImportError> =
        files.stage(uri, maxBytes)

    override suspend fun startUpload(staged: StagedPdf): EmptyResult<DataError.Local> {
        val userId = remote.currentUserId() ?: return Result.Error(DataError.Local.UNKNOWN)
        val entity = DocumentEntity(
            id = staged.id,
            userId = userId,
            title = titleFromFileName(staged.fileName),
            fileName = staged.fileName,
            storagePath = "$userId/${staged.id}.pdf",
            sizeBytes = staged.sizeBytes,
            pageCount = staged.pageCount,
            status = DocumentStatus.UPLOADING.wireName,
            progress = 0,
            error = null,
            createdAtMillis = System.currentTimeMillis(),
            isLocalOnly = true,
        )
        try {
            dao.upsert(entity)
        } catch (e: CancellationException) {
            throw e
        } catch (e: SQLiteFullException) {
            return Result.Error(DataError.Local.DISK_FULL)
        } catch (e: Exception) {
            return Result.Error(DataError.Local.UNKNOWN)
        }
        workScheduler.enqueueUploadAndProcess(staged.id)
        return Result.Success(Unit)
    }

    override suspend fun discardStaged(staged: StagedPdf) {
        files.delete(staged.id)
    }

    override suspend fun clearLocalData() {
        workScheduler.cancelAll()
        dao.deleteAll()
        files.deleteAll()
        textStore.deleteAll()
    }

    private companion object {
        const val SAFETY_POLL_MILLIS = 15_000L
        const val FALLBACK_POLL_MILLIS = 5_000L
    }
}
