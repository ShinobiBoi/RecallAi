package com.besha.recallai.core.domain.repository

import com.besha.recallai.core.domain.util.DataError
import com.besha.recallai.core.domain.util.Result
import com.besha.recallai.core.model.SearchHit
import kotlinx.coroutines.flow.Flow

/** Search by meaning runs on the server; recent searches stay on this device only (M5). */
interface SearchRepository {

    /**
     * Passages of the signed-in user's documents that match [query], best first. With [collectionId], only that
     * collection's documents are searched (M7).
     */
    suspend fun search(query: String, collectionId: String? = null): Result<List<SearchHit>, DataError.Network>

    /** Recent queries, newest first, at most [MAX_RECENT_SEARCHES]. */
    fun observeRecentSearches(): Flow<List<String>>

    /** Moves [query] to the top of the recents; a query that differs only in case or spacing replaces the old one. */
    suspend fun addRecentSearch(query: String)

    suspend fun removeRecentSearch(query: String)

    suspend fun clearRecentSearches()

    /** Called at sign-out. */
    suspend fun clearLocalData()

    companion object {
        const val MAX_RECENT_SEARCHES = 10
    }
}
