package com.besha.recallai.feature.detail.domain.usecase

import com.besha.recallai.core.domain.repository.DocumentRepository
import com.besha.recallai.core.model.Document
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/** The opened document, live from the cache; null once it no longer exists. */
internal class ObserveDocumentUseCase @Inject constructor(
    private val documentRepository: DocumentRepository,
) {
    operator fun invoke(documentId: String): Flow<Document?> = documentRepository.observeDocument(documentId)
}
