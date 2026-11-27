package com.besha.recallai.core.data.database

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
internal interface RecentSearchDao {

    @Query("SELECT `query` FROM recent_searches ORDER BY searchedAtMillis DESC LIMIT :limit")
    fun observe(limit: Int): Flow<List<String>>

    @Upsert
    suspend fun upsert(entity: RecentSearchEntity)

    @Query(
        "DELETE FROM recent_searches WHERE normalized NOT IN " +
            "(SELECT normalized FROM recent_searches ORDER BY searchedAtMillis DESC LIMIT :keep)",
    )
    suspend fun trimTo(keep: Int)

    /** Saves [entity] and keeps only the newest [keep] rows. */
    @Transaction
    suspend fun add(entity: RecentSearchEntity, keep: Int) {
        upsert(entity)
        trimTo(keep)
    }

    @Query("DELETE FROM recent_searches WHERE normalized = :normalized")
    suspend fun delete(normalized: String)

    @Query("DELETE FROM recent_searches")
    suspend fun deleteAll()
}
