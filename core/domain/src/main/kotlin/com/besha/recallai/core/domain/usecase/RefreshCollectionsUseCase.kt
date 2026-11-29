package com.besha.recallai.core.domain.usecase

import com.besha.recallai.core.domain.repository.CollectionRepository
import com.besha.recallai.core.domain.util.DataError
import com.besha.recallai.core.domain.util.EmptyResult
import javax.inject.Inject

/** Pulls collections from the server (Library, Collections, Ask, Search). */
class RefreshCollectionsUseCase @Inject constructor(
    private val repository: CollectionRepository,
) {
    suspend operator fun invoke(): EmptyResult<DataError.Network> = repository.refresh()
}
