package com.besha.recallai.feature.collections.domain.usecase

import com.besha.recallai.core.domain.repository.CollectionRepository
import com.besha.recallai.core.domain.util.DataError
import com.besha.recallai.core.domain.util.EmptyResult
import javax.inject.Inject

/** Deletes the collection and its Ask thread; its documents stay in the library. */
internal class DeleteCollectionUseCase @Inject constructor(
    private val repository: CollectionRepository,
) {
    suspend operator fun invoke(id: String): EmptyResult<DataError.Network> = repository.delete(id)
}
