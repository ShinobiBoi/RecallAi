package com.besha.recallai.feature.detail.domain.usecase

import com.besha.recallai.core.domain.repository.DocumentRepository
import com.besha.recallai.core.domain.util.DataError
import com.besha.recallai.core.domain.util.EmptyResult
import javax.inject.Inject

/** "Delete document" (Details tab) and "Remove document" (Failed state). */
internal class DeleteDocumentUseCase @Inject constructor(
    private val documentRepository: DocumentRepository,
) {
    suspend operator fun invoke(documentId: String): EmptyResult<DataError> =
        documentRepository.deleteDocument(documentId)
}
