package com.besha.recallai.feature.collections.domain.usecase

import com.besha.recallai.core.domain.repository.CollectionRepository
import com.besha.recallai.core.domain.util.DataError
import com.besha.recallai.core.domain.util.EmptyResult
import javax.inject.Inject

internal class AddDocumentsToCollectionUseCase @Inject constructor(
    private val repository: CollectionRepository,
) {
    suspend operator fun invoke(collectionId: String, documentIds: Set<String>): EmptyResult<DataError.Network> =
        repository.addDocuments(collectionId, documentIds)
}
