package com.besha.recallai.feature.search.domain.usecase

import com.besha.recallai.core.domain.repository.SearchRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

internal class ObserveRecentSearchesUseCase @Inject constructor(
    private val searchRepository: SearchRepository,
) {
    operator fun invoke(): Flow<List<String>> = searchRepository.observeRecentSearches()
}
