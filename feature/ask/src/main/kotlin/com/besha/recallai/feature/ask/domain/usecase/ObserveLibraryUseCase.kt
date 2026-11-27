package com.besha.recallai.feature.ask.domain.usecase

import com.besha.recallai.core.domain.repository.DocumentRepository
import com.besha.recallai.core.model.Document
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/** The user's documents, for the scope sheet, titles and suggestions. */
internal class ObserveLibraryUseCase @Inject constructor(
    private val documentRepository: DocumentRepository,
) {
    operator fun invoke(): Flow<List<Document>> = documentRepository.observeDocuments()
}
