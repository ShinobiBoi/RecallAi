package com.besha.recallai.feature.viewer.domain.usecase

import com.besha.recallai.core.domain.repository.DocumentRepository
import com.besha.recallai.core.model.Document
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/** The viewed document (title, page count); null once it is deleted. */
internal class ObserveViewerDocumentUseCase @Inject constructor(
    private val documentRepository: DocumentRepository,
) {
    operator fun invoke(documentId: String): Flow<Document?> = documentRepository.observeDocument(documentId)
}
