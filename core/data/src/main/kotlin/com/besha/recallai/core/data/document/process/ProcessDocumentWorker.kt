package com.besha.recallai.core.data.document.process

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.besha.recallai.core.data.database.DocumentDao
import com.besha.recallai.core.data.database.DocumentEntity
import com.besha.recallai.core.data.document.DocumentRemoteDataSource
import com.besha.recallai.core.data.document.DocumentWorkScheduler
import com.besha.recallai.core.data.document.PdfFileStore
import com.besha.recallai.core.data.document.SUMMARY_FAILED
import com.besha.recallai.core.data.document.toDocumentStatus
import com.besha.recallai.core.data.document.toEntity
import com.besha.recallai.core.data.document.wireName
import com.besha.recallai.core.data.log.DataLog
import com.besha.recallai.core.domain.util.DataError
import com.besha.recallai.core.domain.util.Result as AppResult
import com.besha.recallai.core.model.DocumentError
import com.besha.recallai.core.model.DocumentStatus
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/**
 * Processes one uploaded document (PLAN §6, M3), after [com.besha.recallai.core.data.document.upload.UploadDocumentWorker]:
 * 1. **Extract** (`extracting`): per-page text with PdfBox from the local copy (downloaded from Storage when
 *    missing), cached in [ExtractedTextStore]. No text at all ⇒ failed `no_text`.
 * 2. **Embed** (`embedding`): sends the pages after the server's `processed_pages` to `ingest` in batches of
 *    [BATCH_PAGES]; the last batch makes the document `summarizing`.
 * 3. **Summarize** (`summarizing`, M4): calls `summarize`, which writes the summary and makes it `ready`.
 *    A run that starts on a `summarizing` document (resume, or "Generate summary") begins here.
 * Retryable errors retry with backoff (the text cache and `processed_pages` make that cheap); after
 * [MAX_ATTEMPTS] or a non-retryable error the document is `failed` with a code, except in step 3: a
 * summary that can't be written leaves the document `ready` with `summary_error` (decision 2 of M4).
 */
@HiltWorker
internal class ProcessDocumentWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val dao: DocumentDao,
    private val remote: DocumentRemoteDataSource,
    private val ingest: IngestRemoteDataSource,
    private val summarizer: SummarizeRemoteDataSource,
    private val files: PdfFileStore,
    private val textStore: ExtractedTextStore,
    private val extractor: PdfTextExtractor,
) : CoroutineWorker(context, params) {

    /** Thrown inside [doWork] to stop with a worker result. */
    private class Stop(val result: Result) : Exception()

    override suspend fun doWork(): Result {
        val id = inputData.getString(DocumentWorkScheduler.KEY_DOCUMENT_ID) ?: return Result.failure()
        DataLog.d(DataLog.PROCESS, "[$id] start, attempt ${runAttemptCount + 1}/$MAX_ATTEMPTS")
        // Gone after sign-out or delete.
        val document = dao.getById(id) ?: run {
            DataLog.w(DataLog.PROCESS, "[$id] no local row (signed out or deleted), stopping")
            return Result.failure()
        }
        val status = document.status.toDocumentStatus()
        when (status) {
            DocumentStatus.EXTRACTING, DocumentStatus.EMBEDDING, DocumentStatus.SUMMARIZING -> Unit
            // Ready, failed (Retry enqueues a new run) or still uploading: nothing to do here.
            else -> {
                DataLog.d(DataLog.PROCESS, "[$id] status is ${document.status}, nothing to do")
                return Result.success()
            }
        }

        return try {
            if (status != DocumentStatus.SUMMARIZING) {
                val cached = textStore.read(id)
                if (cached != null) DataLog.d(DataLog.PROCESS, "[$id] using cached text (${cached.size} pages)")
                val pages = cached ?: extract(document)
                val next = embed(document, pages)
                textStore.delete(id)
                if (next == DocumentStatus.SUMMARIZING) summarize(id)
            } else {
                summarize(id)
            }
            DataLog.d(DataLog.PROCESS, "[$id] ready")
            // Pick up the final server row (status, progress) without waiting for Realtime.
            val fresh = remote.fetchDocument(id)
            if (fresh is AppResult.Success) fresh.data?.let { dao.applyServerChange(it.toEntity()) }
            Result.success()
        } catch (stop: Stop) {
            stop.result
        }
    }

    private suspend fun extract(document: DocumentEntity): List<String> {
        val id = document.id
        if (!files.exists(id)) {
            DataLog.d(DataLog.PROCESS, "[$id] local PDF missing, downloading ${document.storagePath}")
            when (val download = remote.downloadPdf(document.storagePath)) {
                is AppResult.Success -> files.write(id, download.data)
                is AppResult.Error -> when (download.error) {
                    // Storage answers 400 or 404 for a missing object.
                    DataError.Network.NOT_FOUND, DataError.Network.BAD_REQUEST -> fail(id, DocumentError.FILE_MISSING)
                    else -> retryOrFail(id, download.error, DocumentError.EXTRACT_FAILED)
                }
            }
        }

        DataLog.d(DataLog.PROCESS, "[$id] extracting text")
        var lastSent = 0
        val result = extractor.extract(files.file(id)) { done, total ->
            val percent = done * 100 / total
            dao.updateProgress(id, percent)
            if (percent >= lastSent + SERVER_PROGRESS_STEP) {
                lastSent = percent
                remote.updateProgress(id, percent) // best effort: other devices see it move
            }
        }
        return when (result) {
            is AppResult.Success -> result.data.also {
                DataLog.d(DataLog.PROCESS, "[$id] extracted ${it.size} pages, ${it.sumOf { page -> page.length }} characters")
                textStore.write(id, it)
            }
            is AppResult.Error -> {
                DataLog.e(DataLog.PROCESS, "[$id] extraction failed: ${result.error.reason}")
                fail(id, result.error.reason)
            }
        }
    }

    /** Returns the status the server moved the document to (`summarizing`, or `ready` from an older ingest). */
    private suspend fun embed(document: DocumentEntity, pages: List<String>): DocumentStatus {
        val id = document.id
        val server = when (val fetched = remote.fetchDocument(id)) {
            is AppResult.Success -> fetched.data ?: throw Stop(Result.failure()) // deleted on the server
            is AppResult.Error -> retryOrFail(id, fetched.error, DocumentError.EMBED_FAILED)
        }
        val serverStatus = server.status.toDocumentStatus()
        if (serverStatus == DocumentStatus.READY || serverStatus == DocumentStatus.SUMMARIZING) {
            DataLog.d(DataLog.PROCESS, "[$id] server already says ${server.status}")
            return serverStatus
        }

        val total = pages.size
        val processed = server.processedPages.coerceIn(0, total)
        // Show the embedding stage right away instead of after the first batch returns.
        dao.updateProcessing(id, DocumentStatus.EMBEDDING.wireName, processed * 100 / total, processed)

        var next = DocumentStatus.EMBEDDING
        val batches = planBatches(total, processed, BATCH_PAGES)
        DataLog.d(DataLog.PROCESS, "[$id] embedding: $total pages, resuming after page $processed, ${batches.size} batch(es)")
        for (range in batches) {
            DataLog.d(DataLog.PROCESS, "[$id] ingest pages ${range.first}-${range.last}")
            val request = IngestRequestDto(
                documentId = id,
                pages = range.map { page -> IngestPageDto(page = page, text = pages[page - 1]) },
                firstPage = range.first,
                lastPage = range.last,
                totalPages = total,
            )
            when (val response = ingest.ingest(request)) {
                is AppResult.Success -> {
                    DataLog.d(
                        DataLog.PROCESS,
                        "[$id] ingest ok: ${response.data.status}, ${response.data.progress}%, ${response.data.processedPages} pages done",
                    )
                    next = response.data.status.toDocumentStatus()
                    dao.updateProcessing(
                        id = id,
                        status = next.wireName,
                        progress = response.data.progress.coerceIn(0, 100),
                        processedPages = response.data.processedPages,
                    )
                }
                is AppResult.Error -> when (response.error.also {
                    DataLog.w(DataLog.PROCESS, "[$id] ingest pages ${range.first}-${range.last} failed: $it")
                }) {
                    DataError.Network.NOT_FOUND -> throw Stop(Result.failure()) // deleted meanwhile
                    // Someone else moved it on (another device's Retry, or failed): this run is stale.
                    DataError.Network.CONFLICT -> throw Stop(Result.success())
                    DataError.Network.BAD_REQUEST, DataError.Network.PAYLOAD_TOO_LARGE ->
                        fail(id, DocumentError.EMBED_FAILED)
                    else -> retryOrFail(id, response.error, DocumentError.EMBED_FAILED)
                }
            }
        }
        return next
    }

    /** Step 3. Never fails the document: giving up leaves it Ready with a summary error. */
    private suspend fun summarize(id: String) {
        DataLog.d(DataLog.PROCESS, "[$id] summarizing")
        dao.updateSummaryState(id, DocumentStatus.SUMMARIZING.wireName, progress = 100, summaryError = null)
        when (val response = summarizer.summarize(id)) {
            is AppResult.Success -> DataLog.d(
                DataLog.PROCESS,
                "[$id] summary ok: ${response.data.summary?.keyPoints?.size ?: 0} key points",
            )
            is AppResult.Error -> when (response.error.also { DataLog.w(DataLog.PROCESS, "[$id] summarize failed: $it") }) {
                DataError.Network.NOT_FOUND -> throw Stop(Result.failure()) // deleted meanwhile
                DataError.Network.CONFLICT -> throw Stop(Result.success()) // moved on elsewhere: stale run
                DataError.Network.BAD_REQUEST -> giveUpSummary(id)
                else -> if (response.error in RETRYABLE && runAttemptCount + 1 < MAX_ATTEMPTS) {
                    DataLog.w(DataLog.PROCESS, "[$id] summary will retry (attempt ${runAttemptCount + 1}/$MAX_ATTEMPTS)")
                    throw Stop(Result.retry())
                } else {
                    giveUpSummary(id)
                }
            }
        }
    }

    private suspend fun giveUpSummary(id: String): Nothing {
        DataLog.e(DataLog.PROCESS, "[$id] -> ready without a summary ($SUMMARY_FAILED)")
        dao.updateSummaryState(id, DocumentStatus.READY.wireName, progress = 100, summaryError = SUMMARY_FAILED)
        remote.markSummaryFailed(id) // best effort, like fail()
        throw Stop(Result.success())
    }

    private suspend fun retryOrFail(id: String, error: DataError.Network, code: DocumentError): Nothing =
        if (error in RETRYABLE && runAttemptCount + 1 < MAX_ATTEMPTS) {
            DataLog.w(DataLog.PROCESS, "[$id] $error, will retry (attempt ${runAttemptCount + 1}/$MAX_ATTEMPTS)")
            throw Stop(Result.retry())
        } else {
            val why = if (error in RETRYABLE) "out of attempts" else "not retryable"
            DataLog.e(DataLog.PROCESS, "[$id] $error ($why)")
            fail(id, code)
        }

    private suspend fun fail(id: String, error: DocumentError): Nothing {
        DataLog.e(DataLog.PROCESS, "[$id] -> failed with ${error.wireName}")
        val failed = DocumentStatus.FAILED.wireName
        dao.updateStatus(id, failed, progress = 0, error = error.wireName)
        // Best effort: the network may still be down; the next refresh would then show the server state.
        remote.updateStatus(id, failed, progress = 0, error = error.wireName)
        textStore.delete(id)
        throw Stop(Result.failure())
    }

    private companion object {
        const val BATCH_PAGES = 20
        const val MAX_ATTEMPTS = 5
        const val SERVER_PROGRESS_STEP = 10

        val RETRYABLE = setOf(
            DataError.Network.NO_INTERNET,
            DataError.Network.REQUEST_TIMEOUT,
            DataError.Network.TOO_MANY_REQUESTS,
            DataError.Network.SERVER_ERROR,
            DataError.Network.SERVICE_UNAVAILABLE,
            DataError.Network.UNAUTHORIZED, // the session may refresh before the next attempt
            DataError.Network.SERIALIZATION,
            DataError.Network.UNKNOWN,
        )
    }
}
