package com.besha.recallai.core.data.document

import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.besha.recallai.core.data.document.process.ProcessDocumentWorker
import com.besha.recallai.core.data.document.upload.UploadDocumentWorker
import java.util.concurrent.TimeUnit
import javax.inject.Inject

/**
 * One unique work chain per document: upload → process. Both steps wait for a network connection and
 * retry with exponential backoff. If the upload fails for good, WorkManager skips the process step.
 */
internal class DocumentWorkScheduler @Inject constructor(
    private val workManager: WorkManager,
) {
    /** A new upload. [replace] restarts a chain that is still queued (Retry). */
    fun enqueueUploadAndProcess(documentId: String, replace: Boolean = false) {
        workManager
            .beginUniqueWork(uniqueName(documentId), policy(replace), request<UploadDocumentWorker>(documentId))
            .then(request<ProcessDocumentWorker>(documentId))
            .enqueue()
    }

    /** Processing only (the file is already on the server). Replaces any queued chain for the document. */
    fun enqueueProcess(documentId: String) {
        workManager.enqueueUniqueWork(
            uniqueName(documentId),
            ExistingWorkPolicy.REPLACE,
            request<ProcessDocumentWorker>(documentId),
        )
    }

    /** Stops whatever is queued or running for one document (delete). */
    fun cancel(documentId: String) {
        workManager.cancelUniqueWork(uniqueName(documentId))
    }

    fun cancelAll() {
        workManager.cancelAllWorkByTag(TAG)
        workManager.cancelAllWorkByTag(LEGACY_UPLOAD_TAG)
    }

    private fun policy(replace: Boolean) = if (replace) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP

    private inline fun <reified W : androidx.work.ListenableWorker> request(documentId: String): OneTimeWorkRequest =
        OneTimeWorkRequestBuilder<W>()
            .setInputData(workDataOf(KEY_DOCUMENT_ID to documentId))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, BACKOFF_SECONDS, TimeUnit.SECONDS)
            .addTag(TAG)
            .build()

    private fun uniqueName(documentId: String) = "$TAG-$documentId"

    companion object {
        const val KEY_DOCUMENT_ID = "document_id"
        private const val TAG = "document-work"

        /** M2 queued uploads under this tag; still cancelled on sign-out. */
        private const val LEGACY_UPLOAD_TAG = "document-upload"
        private const val BACKOFF_SECONDS = 15L
    }
}
