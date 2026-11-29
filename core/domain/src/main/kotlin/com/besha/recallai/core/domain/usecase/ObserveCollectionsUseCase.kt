package com.besha.recallai.core.domain.usecase

import com.besha.recallai.core.domain.repository.CollectionRepository
import com.besha.recallai.core.model.Collection
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/** The user's collections, most recently updated first (Library, Collections, Detail, Ask, Search). */
class ObserveCollectionsUseCase @Inject constructor(
    private val repository: CollectionRepository,
) {
    operator fun invoke(): Flow<List<Collection>> = repository.observeCollections()
}
