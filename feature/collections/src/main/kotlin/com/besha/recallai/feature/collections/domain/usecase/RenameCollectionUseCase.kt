package com.besha.recallai.feature.collections.domain.usecase

import com.besha.recallai.core.domain.repository.CollectionRepository
import com.besha.recallai.core.domain.usecase.ValidateCollectionNameUseCase
import com.besha.recallai.core.domain.util.CollectionError
import com.besha.recallai.core.domain.util.EmptyResult
import com.besha.recallai.core.domain.util.Result
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/** Validates [name] (its own old name doesn't count as a duplicate), then renames on the server. */
internal class RenameCollectionUseCase @Inject constructor(
    private val repository: CollectionRepository,
    private val validateName: ValidateCollectionNameUseCase,
) {
    suspend operator fun invoke(id: String, name: String): EmptyResult<CollectionError> =
        when (val valid = validateName(name, repository.observeCollections().first(), renamingId = id)) {
            is Result.Error -> Result.Error(CollectionError.Name(valid.error))
            is Result.Success -> repository.rename(id, valid.data)
        }
}
