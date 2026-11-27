package com.besha.recallai.core.domain.repository

import com.besha.recallai.core.domain.util.DataError
import com.besha.recallai.core.domain.util.EmptyResult
import com.besha.recallai.core.domain.util.PdfImportError
import com.besha.recallai.core.domain.util.Result
import com.besha.recallai.core.model.Document
import com.besha.recallai.core.model.StagedPdf
import kotlinx.coroutines.flow.Flow

/** Supabase is the source of truth; the local cache backs [observeDocuments]. */
interface DocumentRepository {

    /** The signed-in user's documents, newest first. */
    fun observeDocuments(): Flow<List<Document>>

    /** One document of the signed-in user, or null when it doesn't exist (deleted, signed out). */
    fun observeDocument(id: String): Flow<Document?>

    /**
     * Keeps the cache live while any document is processing: listens to server changes (Realtime) and
     * falls back to polling. Suspends until cancelled; collect it while a screen showing documents is visible.
     */
    suspend fun syncProcessingUpdates()

    /**
     * Restarts a failed (or stuck) document: re-runs the upload if the server never got the file,
     * otherwise processing from text extraction.
     */
    suspend fun retryProcessing(id: String): EmptyResult<DataError>

    /**
     * Asks for a (new) summary of a Ready document: it goes back to `summarizing` and the background
     * worker runs the summary step. Used for documents processed before M4 and after a failed summary.
     */
    suspend fun generateSummary(id: String): EmptyResult<DataError>

    /**
     * Deletes the document everywhere: its queued work, the Storage file, the server row (chunks go with
     * it), then the cached row and local files. Nothing is removed locally when the server part fails.
     */
    suspend fun deleteDocument(id: String): EmptyResult<DataError>

    /** Pulls the user's documents from the server into the cache. */
    suspend fun refresh(): EmptyResult<DataError.Network>

    /**
     * Copies the picked file ([uri] is a content URI string) into app storage and reads its name,
     * size and page count. Stops early with [PdfImportError.TOO_LARGE] once more than [maxBytes] are read.
     */
    suspend fun stagePdf(uri: String, maxBytes: Long): Result<StagedPdf, PdfImportError>

    /** Adds the staged PDF to the library as `uploading` and schedules the background upload. */
    suspend fun startUpload(staged: StagedPdf): EmptyResult<DataError.Local>

    /** Deletes a staged copy that won't be uploaded. */
    suspend fun discardStaged(staged: StagedPdf)

    /** Removes cached rows, local PDF copies and pending uploads (sign-out). */
    suspend fun clearLocalData()
}
