package com.besha.recallai.core.testing

import com.besha.recallai.core.domain.repository.PdfRepository
import com.besha.recallai.core.domain.util.DataError
import com.besha.recallai.core.domain.util.Result
import com.besha.recallai.core.model.PageRect
import kotlinx.coroutines.CompletableDeferred

class FakePdfRepository : PdfRepository {

    var fileResult: Result<String, DataError> = Result.Success("/cache/doc.pdf")
    var fileGate: CompletableDeferred<Unit>? = null
    var passageRects: List<PageRect> = emptyList()
    val fileRequests = mutableListOf<String>()
    val passageRequests = mutableListOf<Triple<String, Int, String>>()
    var clearCacheCalls = 0
        private set

    override suspend fun getPdfFile(documentId: String): Result<String, DataError> {
        fileRequests += documentId
        fileGate?.await()
        return fileResult
    }

    override suspend fun findPassage(path: String, page: Int, passage: String): List<PageRect> {
        passageRequests += Triple(path, page, passage)
        return passageRects
    }

    override suspend fun clearCache() {
        clearCacheCalls++
    }
}
