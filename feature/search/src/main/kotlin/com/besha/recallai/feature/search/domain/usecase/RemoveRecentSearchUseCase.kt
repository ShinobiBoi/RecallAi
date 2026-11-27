package com.besha.recallai.feature.search.domain.usecase

import com.besha.recallai.core.domain.repository.SearchRepository
import javax.inject.Inject

internal class RemoveRecentSearchUseCase @Inject constructor(
    private val searchRepository: SearchRepository,
) {
    suspend operator fun invoke(query: String) = searchRepository.removeRecentSearch(query)
}
