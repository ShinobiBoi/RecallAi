package com.besha.recallai.feature.collections.domain.usecase

import com.besha.recallai.core.domain.repository.CollectionRepository
import com.besha.recallai.core.domain.util.DataError
import com.besha.recallai.core.domain.util.EmptyResult
import javax.inject.Inject

/** Takes the document out of the collection; the document itself stays in the library. */
internal class RemoveDocumentFromCollectionUseCase @Inject constructor(
    private val repository: CollectionRepository,
) {
    suspend operator fun invoke(collectionId: String, documentId: String): EmptyResult<DataError.Network> =
        repository.removeDocument(collectionId, documentId)
}
