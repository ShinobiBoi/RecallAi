package com.besha.recallai.feature.collections.domain.usecase

import com.besha.recallai.core.domain.repository.CollectionRepository
import com.besha.recallai.core.model.Collection
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/** One collection; null once it is deleted. */
internal class ObserveCollectionUseCase @Inject constructor(
    private val repository: CollectionRepository,
) {
    operator fun invoke(id: String): Flow<Collection?> = repository.observeCollection(id)
}
