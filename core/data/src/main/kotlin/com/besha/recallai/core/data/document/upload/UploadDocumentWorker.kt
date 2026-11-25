package com.besha.recallai.core.data.document.upload

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.besha.recallai.core.data.database.DocumentDao
import com.besha.recallai.core.data.database.DocumentEntity
import com.besha.recallai.core.data.document.DocumentRemoteDataSource
import com.besha.recallai.core.data.document.PdfFileStore
import com.besha.recallai.core.data.document.toEntity
import com.besha.recallai.core.data.document.toInsertDto
import com.besha.recallai.core.data.document.wireName
import com.besha.recallai.core.domain.util.DataError
import com.besha.recallai.core.domain.util.EmptyResult
import com.besha.recallai.core.domain.util.Result as AppResult
import com.besha.recallai.core.model.DocumentStatus
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/**
 * Uploads one staged PDF (PLAN §6):
 * 1. create the `documents` row (`uploading`), idempotent on retry;
 * 2. upload the file to `pdfs/{user_id}/{id}.pdf`, writing progress to Room;
 * 3. move the row to `extracting` (M3 continues the pipeline from there).
 * Network failures retry with backoff; after [MAX_ATTEMPTS] or a non-retryable error the document is `failed`.
 */
@HiltWorker
internal class UploadDocumentWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val dao: DocumentDao,
    private val remote: DocumentRemoteDataSource,
    private val files: PdfFileStore,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val id = inputData.getString(KEY_DOCUMENT_ID) ?: return Result.failure()
        // Gone after sign-out, or already past the upload step: nothing to do.
        val document = dao.getById(id) ?: return Result.failure()
        if (document.status != DocumentStatus.UPLOADING.wireName) return Result.success()

        val bytes = files.readBytes(id) ?: return fail(document, ERROR_FILE_MISSING)

        remote.insertDocument(document.toInsertDto()).orElse { return handle(document, it) }
        dao.markOnServer(id)

        var lastWritten = -PROGRESS_STEP
        remote.uploadPdf(document.storagePath, bytes) { percent ->
            if (percent >= lastWritten + PROGRESS_STEP || percent == 100) {
                lastWritten = percent
                dao.updateProgress(id, percent)
            }
        }.orElse { return handle(document, it) }

        remote.updateStatus(id, DocumentStatus.EXTRACTING.wireName, progress = 0, error = null)
            .orElse { return handle(document, it) }
        dao.updateStatus(id, DocumentStatus.EXTRACTING.wireName, progress = 0, error = null)

        // Pick up server-set columns (created_at) without waiting for the next refresh.
        val fresh = remote.fetchDocument(id)
        if (fresh is AppResult.Success) fresh.data?.let { dao.upsert(it.toEntity()) }
        return Result.success()
    }

    private suspend fun handle(document: DocumentEntity, error: DataError.Network): Result =
        if (error in RETRYABLE && runAttemptCount + 1 < MAX_ATTEMPTS) {
            Result.retry()
        } else {
            fail(document, ERROR_UPLOAD_FAILED)
        }

    private suspend fun fail(document: DocumentEntity, code: String): Result {
        val failed = DocumentStatus.FAILED.wireName
        dao.updateStatus(document.id, failed, progress = 0, error = code)
        // Best effort: the server row may not exist, or the network may still be down.
        remote.updateStatus(document.id, failed, progress = 0, error = code)
        return Result.failure()
    }

    private inline fun EmptyResult<DataError.Network>.orElse(onError: (DataError.Network) -> Nothing) {
        if (this is AppResult.Error) onError(error)
    }

    companion object {
        const val KEY_DOCUMENT_ID = "document_id"
        private const val MAX_ATTEMPTS = 5
        private const val PROGRESS_STEP = 5
        const val ERROR_UPLOAD_FAILED = "upload_failed"
        const val ERROR_FILE_MISSING = "file_missing"

        private val RETRYABLE = setOf(
            DataError.Network.NO_INTERNET,
            DataError.Network.REQUEST_TIMEOUT,
            DataError.Network.TOO_MANY_REQUESTS,
            DataError.Network.SERVER_ERROR,
            DataError.Network.SERVICE_UNAVAILABLE,
            DataError.Network.UNAUTHORIZED, // the session may refresh before the next attempt
            DataError.Network.UNKNOWN,
        )
    }
}
