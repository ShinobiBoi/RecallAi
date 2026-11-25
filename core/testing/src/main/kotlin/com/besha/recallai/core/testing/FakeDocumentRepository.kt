package com.besha.recallai.core.testing

import com.besha.recallai.core.domain.repository.DocumentRepository
import com.besha.recallai.core.domain.util.DataError
import com.besha.recallai.core.domain.util.EmptyResult
import com.besha.recallai.core.domain.util.PdfImportError
import com.besha.recallai.core.domain.util.Result
import com.besha.recallai.core.model.Document
import com.besha.recallai.core.model.StagedPdf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow

class FakeDocumentRepository : DocumentRepository {

    /** Nothing is emitted until a test calls [emitDocuments], like a cache that hasn't loaded yet. */
    val documents = MutableSharedFlow<List<Document>>(replay = 1)

    var refreshResult: EmptyResult<DataError.Network> = Result.Success(Unit)
    var stageResult: Result<StagedPdf, PdfImportError> =
        Result.Success(StagedPdf(id = "doc-1", fileName = "file.pdf", sizeBytes = 1_000, pageCount = 10))
    var startUploadResult: EmptyResult<DataError.Local> = Result.Success(Unit)

    /** When set, refresh and stagePdf suspend until completed, so tests can observe loading states. */
    var refreshGate: CompletableDeferred<Unit>? = null
    var stageGate: CompletableDeferred<Unit>? = null

    var refreshCalls = 0
        private set
    val stageCalls = mutableListOf<Pair<String, Long>>()
    val startedUploads = mutableListOf<StagedPdf>()
    val discarded = mutableListOf<StagedPdf>()
    var clearLocalDataCalls = 0
        private set

    suspend fun emitDocuments(list: List<Document>) = documents.emit(list)

    override fun observeDocuments(): Flow<List<Document>> = documents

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
