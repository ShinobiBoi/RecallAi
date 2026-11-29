package com.besha.recallai.feature.collections.domain.usecase

import com.besha.recallai.core.domain.repository.DocumentRepository
import com.besha.recallai.core.model.Document
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/** The library, newest first: titles and status of a collection's documents, and the "Add documents" list. */
internal class ObserveDocumentsUseCase @Inject constructor(
    private val repository: DocumentRepository,
) {
    operator fun invoke(): Flow<List<Document>> = repository.observeDocuments()
}
