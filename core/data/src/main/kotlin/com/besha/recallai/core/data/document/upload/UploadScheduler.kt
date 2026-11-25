package com.besha.recallai.core.data.document.upload

import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.util.concurrent.TimeUnit
import javax.inject.Inject

/** Queues one [UploadDocumentWorker] per document; it waits for a network connection. */
internal class UploadScheduler @Inject constructor(
    private val workManager: WorkManager,
) {
    fun enqueue(documentId: String) {
        val request = OneTimeWorkRequestBuilder<UploadDocumentWorker>()
            .setInputData(workDataOf(UploadDocumentWorker.KEY_DOCUMENT_ID to documentId))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, BACKOFF_SECONDS, TimeUnit.SECONDS)
            .addTag(TAG)
            .build()
        workManager.enqueueUniqueWork("$TAG-$documentId", ExistingWorkPolicy.KEEP, request)
    }

    fun cancelAll() {
        workManager.cancelAllWorkByTag(TAG)
    }

    private companion object {
        const val TAG = "document-upload"
        const val BACKOFF_SECONDS = 15L
    }
}
