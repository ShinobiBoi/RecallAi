 package com.besha.recallai.feature.detail.domain.usecase

import com.besha.recallai.core.domain.repository.DocumentRepository
import com.besha.recallai.core.domain.util.DataError
import com.besha.recallai.core.domain.util.EmptyResult
import javax.inject.Inject

/** "Generate summary" (no summary yet) and "Try again" (the summary failed) on the Summary tab. */
internal class GenerateSummaryUseCase @Inject constructor(
    private val documentRepository: DocumentRepository,
) {
    suspend operator fun invoke(documentId: String): EmptyResult<DataError> =
        documentRepository.generateSummary(documentId)
}
