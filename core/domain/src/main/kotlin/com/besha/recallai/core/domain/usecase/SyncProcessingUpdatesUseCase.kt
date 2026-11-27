package com.besha.recallai.core.domain.usecase

import com.besha.recallai.core.domain.repository.DocumentRepository
import javax.inject.Inject

/** Live processing status while a screen is visible (Library, Detail). Suspends until cancelled. */
class SyncProcessingUpdatesUseCase @Inject constructor(
    private val documentRepository: DocumentRepository,
) {
    suspend operator fun invoke() = documentRepository.syncProcessingUpdates()
}
