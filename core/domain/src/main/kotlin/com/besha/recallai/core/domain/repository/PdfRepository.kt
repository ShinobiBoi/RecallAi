package com.besha.recallai.core.domain.repository

import com.besha.recallai.core.domain.util.DataError
import com.besha.recallai.core.domain.util.Result
import com.besha.recallai.core.model.PageRect

/** PDF files for the viewer (M6). */
interface PdfRepository {

    /**
     * Path of a readable copy of the document's PDF: the local upload copy, or a download from the
     * server into the cache (another device, reinstall).
     */
    suspend fun getPdfFile(documentId: String): Result<String, DataError>

    /**
     * Where [passage] is on [page] (1-based) of the PDF at [path], as rectangles (one per text line).
     * Empty when it can't be found; finding it is best effort.
     */
    suspend fun findPassage(path: String, page: Int, passage: String): List<PageRect>

    /** Removes downloaded copies (sign-out). Upload copies belong to [DocumentRepository.clearLocalData]. */
    suspend fun clearCache()
}
