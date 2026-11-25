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
