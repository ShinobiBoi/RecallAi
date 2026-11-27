package com.besha.recallai.core.domain.usecase

import com.besha.recallai.core.domain.repository.DocumentRepository
import com.besha.recallai.core.domain.util.DataError
import com.besha.recallai.core.domain.util.EmptyResult
import javax.inject.Inject

/** Retry from the Library row or the Detail Failed state. */
class RetryProcessingUseCase @Inject constructor(
    private val documentRepository: DocumentRepository,
) {
    suspend operator fun invoke(documentId: String): EmptyResult<DataError> =
        documentRepository.retryProcessing(documentId)
}
