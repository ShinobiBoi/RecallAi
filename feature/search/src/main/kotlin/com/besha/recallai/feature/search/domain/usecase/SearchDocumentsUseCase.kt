package com.besha.recallai.feature.search.domain.usecase

import com.besha.recallai.core.domain.repository.SearchRepository
import com.besha.recallai.core.domain.util.DataError
import com.besha.recallai.core.domain.util.Result
import com.besha.recallai.core.domain.util.onSuccess
import com.besha.recallai.core.model.SearchHit
import javax.inject.Inject

/** Searches by meaning; a search that worked is saved to the recent searches. */
internal class SearchDocumentsUseCase @Inject constructor(
    private val searchRepository: SearchRepository,
) {
    suspend operator fun invoke(query: String): Result<List<SearchHit>, DataError.Network> =
        searchRepository.search(query).onSuccess { searchRepository.addRecentSearch(query) }
}
