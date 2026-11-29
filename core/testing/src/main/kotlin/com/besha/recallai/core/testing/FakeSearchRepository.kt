package com.besha.recallai.core.testing

import com.besha.recallai.core.domain.repository.SearchRepository
import com.besha.recallai.core.domain.util.DataError
import com.besha.recallai.core.domain.util.Result
import com.besha.recallai.core.model.SearchHit
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeSearchRepository : SearchRepository {

    var searchResult: Result<List<SearchHit>, DataError.Network> = Result.Success(emptyList())

    /** Per-query results; falls back to [searchResult]. */
    val resultsByQuery = mutableMapOf<String, Result<List<SearchHit>, DataError.Network>>()

    /** Per-query gates: search(query) suspends until its gate completes. */
    val gates = mutableMapOf<String, CompletableDeferred<Unit>>()

    val searches = mutableListOf<String>()

    /** The collection id of each search, in order (null = all documents). */
    val searchCollections = mutableListOf<String?>()
    var clearLocalDataCalls = 0
        private set

    val recents = MutableStateFlow<List<String>>(emptyList())

    override suspend fun search(query: String, collectionId: String?): Result<List<SearchHit>, DataError.Network> {
        searches += query
        searchCollections += collectionId
        gates[query]?.await()
        return resultsByQuery[query] ?: searchResult
    }

    override fun observeRecentSearches(): Flow<List<String>> = recents

    override suspend fun addRecentSearch(query: String) {
        val key = query.normalizedQuery()
        recents.value = (listOf(query) + recents.value.filterNot { it.normalizedQuery() == key })
            .take(SearchRepository.MAX_RECENT_SEARCHES)
    }

    override suspend fun removeRecentSearch(query: String) {
        recents.value = recents.value - query
    }

    override suspend fun clearRecentSearches() {
        recents.value = emptyList()
    }

    override suspend fun clearLocalData() {
        clearLocalDataCalls++
        recents.value = emptyList()
    }

    private fun String.normalizedQuery() = trim().replace(Regex("\\s+"), " ").lowercase()
}
