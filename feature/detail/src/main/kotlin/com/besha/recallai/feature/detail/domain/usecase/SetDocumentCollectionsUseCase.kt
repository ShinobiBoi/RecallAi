package com.besha.recallai.feature.detail.domain.usecase

import com.besha.recallai.core.domain.repository.CollectionRepository
import com.besha.recallai.core.domain.util.DataError
import com.besha.recallai.core.domain.util.EmptyResult
import javax.inject.Inject

/** Puts the document in exactly [collectionIds] (M7, the Collection sheet on the Details tab). */
internal class SetDocumentCollectionsUseCase @Inject constructor(
    private val repository: CollectionRepository,
) {
    suspend operator fun invoke(documentId: String, collectionIds: Set<String>): EmptyResult<DataError.Network> =
        repository.setDocumentCollections(documentId, collectionIds)
}
