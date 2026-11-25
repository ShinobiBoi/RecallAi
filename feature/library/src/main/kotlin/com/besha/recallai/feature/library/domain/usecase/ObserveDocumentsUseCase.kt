package com.besha.recallai.feature.library.domain.usecase

import com.besha.recallai.core.domain.repository.DocumentRepository
import com.besha.recallai.core.model.Document
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class ObserveDocumentsUseCase @Inject constructor(
    private val documentRepository: DocumentRepository,
) {
    operator fun invoke(): Flow<List<Document>> = documentRepository.observeDocuments()
}
