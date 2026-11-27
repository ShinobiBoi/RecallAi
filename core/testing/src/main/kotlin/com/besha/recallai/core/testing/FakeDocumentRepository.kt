package com.besha.recallai.core.testing

import com.besha.recallai.core.domain.repository.DocumentRepository
import com.besha.recallai.core.domain.util.DataError
import com.besha.recallai.core.domain.util.EmptyResult
import com.besha.recallai.core.domain.util.PdfImportError
import com.besha.recallai.core.domain.util.Result
import com.besha.recallai.core.model.Document
import com.besha.recallai.core.model.StagedPdf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.map

class FakeDocumentRepository : DocumentRepository {

    /** Nothing is emitted until a test calls [emitDocuments], like a cache that hasn't loaded yet. */
    val documents = MutableSharedFlow<List<Document>>(replay = 1)

    var refreshResult: EmptyResult<DataError.Network> = Result.Success(Unit)
    var stageResult: Result<StagedPdf, PdfImportError> =
        Result.Success(StagedPdf(id = "doc-1", fileName = "file.pdf", sizeBytes = 1_000, pageCount = 10))
    var startUploadResult: EmptyResult<DataError.Local> = Result.Success(Unit)
    var retryResult: EmptyResult<DataError> = Result.Success(Unit)
    var generateSummaryResult: EmptyResult<DataError> = Result.Success(Unit)
    var deleteResult: EmptyResult<DataError> = Result.Success(Unit)

    /** When set, refresh and stagePdf suspend until completed, so tests can observe loading states. */
    var refreshGate: CompletableDeferred<Unit>? = null
    var stageGate: CompletableDeferred<Unit>? = null
    var retryGate: CompletableDeferred<Unit>? = null
    var deleteGate: CompletableDeferred<Unit>? = null

    var refreshCalls = 0
        private set
    val stageCalls = mutableListOf<Pair<String, Long>>()
    val startedUploads = mutableListOf<StagedPdf>()
    val discarded = mutableListOf<StagedPdf>()
    var clearLocalDataCalls = 0
        private set
    val retried = mutableListOf<String>()
    val summaryRequests = mutableListOf<String>()
    val deleted = mutableListOf<String>()

    /** True while a collector of [syncProcessingUpdates] is active. */
    var isSyncing = false
        private set
    var syncStarts = 0
        private set

    suspend fun emitDocuments(list: List<Document>) = documents.emit(list)

    override fun observeDocuments(): Flow<List<Document>> = documents

    override fun observeDocument(id: String): Flow<Document?> =
        documents.map { list -> list.firstOrNull { it.id == id } }

    override suspend fun syncProcessingUpdates() {
        syncStarts++
        isSyncing = true
        try {
            awaitCancellation()
        } finally {
            isSyncing = false
        }
    }

    override suspend fun retryProcessing(id: String): EmptyResult<DataError> {
        retried += id
        retryGate?.await()
        return retryResult
    }

    override suspend fun generateSummary(id: String): EmptyResult<DataError> {
        summaryRequests += id
        return generateSummaryResult
    }

    /** On success the document also disappears from [documents], like the real cache. */
    override suspend fun deleteDocument(id: String): EmptyResult<DataError> {
        deleted += id
        deleteGate?.await()
        val result = deleteResult
        if (result is Result.Success) {
            documents.replayCache.lastOrNull()?.let { list -> documents.emit(list.filterNot { it.id == id }) }
        }
        return result
    }

    override suspend fun refresh(): EmptyResult<DataError.Network> {
        refreshCalls++
        refreshGate?.await()
        return refreshResult
    }

    override suspend fun stagePdf(uri: String, maxBytes: Long): Result<StagedPdf, PdfImportError> {
        stageCalls += uri to maxBytes
        stageGate?.await()
        return stageResult
    }

    override suspend fun startUpload(staged: StagedPdf): EmptyResult<DataError.Local> {
        startedUploads += staged
        return startUploadResult
    }

    override suspend fun discardStaged(staged: StagedPdf) {
        discarded += staged
    }

    override suspend fun clearLocalData() {
        clearLocalDataCalls++
    }
}
