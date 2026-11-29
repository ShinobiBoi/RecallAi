package com.besha.recallai.core.domain.usecase

import com.besha.recallai.core.domain.repository.CollectionRepository
import com.besha.recallai.core.domain.util.CollectionError
import com.besha.recallai.core.domain.util.Result
import com.besha.recallai.core.model.Collection
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/** Validates [name] against the cached collections, then creates it on the server (Collections, Detail). */
class CreateCollectionUseCase @Inject constructor(
    private val repository: CollectionRepository,
    private val validateName: ValidateCollectionNameUseCase,
) {
    suspend operator fun invoke(name: String): Result<Collection, CollectionError> =
        when (val valid = validateName(name, repository.observeCollections().first())) {
            is Result.Error -> Result.Error(CollectionError.Name(valid.error))
            is Result.Success -> repository.create(valid.data)
        }
}
