package com.besha.recallai.core.data.search

import com.besha.recallai.core.data.database.RecentSearchDao
import com.besha.recallai.core.data.database.RecentSearchEntity
import com.besha.recallai.core.domain.repository.SearchRepository
import com.besha.recallai.core.domain.repository.SearchRepository.Companion.MAX_RECENT_SEARCHES
import com.besha.recallai.core.domain.util.DataError
import com.besha.recallai.core.domain.util.Result
import com.besha.recallai.core.domain.util.map
import com.besha.recallai.core.model.SearchHit
import kotlinx.coroutines.flow.Flow
import java.time.Clock
import javax.inject.Inject

internal class SearchRepositoryImpl @Inject constructor(
    private val remote: SearchRemoteDataSource,
    private val recentDao: RecentSearchDao,
    private val clock: Clock,
) : SearchRepository {

    override suspend fun search(query: String, collectionId: String?): Result<List<SearchHit>, DataError.Network> {
        val cleaned = query.cleanQuery()
        if (cleaned.isEmpty()) return Result.Success(emptyList())
        return remote.search(cleaned, collectionId).map { response ->
            response.results.map { it.toSearchHit() }.sortedByDescending { it.similarity }
        }
    }

    override fun observeRecentSearches(): Flow<List<String>> = recentDao.observe(MAX_RECENT_SEARCHES)

    override suspend fun addRecentSearch(query: String) {
        val cleaned = query.cleanQuery()
        if (cleaned.isEmpty()) return
        recentDao.add(
            RecentSearchEntity(
                normalized = cleaned.lowercase(),
                query = cleaned,
                searchedAtMillis = clock.millis(),
            ),
            keep = MAX_RECENT_SEARCHES,
        )
    }

    override suspend fun removeRecentSearch(query: String) {
        recentDao.delete(query.normalizedQuery())
    }

    override suspend fun clearRecentSearches() {
        recentDao.deleteAll()
    }

    override suspend fun clearLocalData() {
        recentDao.deleteAll()
    }
}
