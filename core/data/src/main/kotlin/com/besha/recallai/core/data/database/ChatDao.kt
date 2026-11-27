package com.besha.recallai.core.data.database

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
internal interface ChatDao {

    @Query("SELECT * FROM chat_messages WHERE scopeKey = :scopeKey ORDER BY createdAtMillis ASC, id ASC")
    fun observeThread(scopeKey: String): Flow<List<ChatMessageEntity>>

    @Upsert
    suspend fun upsert(entities: List<ChatMessageEntity>)

    @Query("DELETE FROM chat_messages WHERE id = :id")
    suspend fun delete(id: String)

    /** Keeps pending questions: they belong to an answer that is still streaming. */
    @Query("DELETE FROM chat_messages WHERE scopeKey = :scopeKey AND status != 'pending'")
    suspend fun deleteSavedInScope(scopeKey: String)

    @Query("DELETE FROM chat_messages WHERE scopeKey = :scopeKey")
    suspend fun deleteScope(scopeKey: String)

    /** Server wins: the saved messages of the thread become exactly [entities]. */
    @Transaction
    suspend fun replaceThread(scopeKey: String, entities: List<ChatMessageEntity>) {
        deleteSavedInScope(scopeKey)
        upsert(entities)
    }

    /** The pending question becomes the saved question + answer in one step (no double question on screen). */
    @Transaction
    suspend fun replacePending(pendingId: String, entities: List<ChatMessageEntity>) {
        delete(pendingId)
        upsert(entities)
    }

    @Query("DELETE FROM chat_messages")
    suspend fun deleteAll()
}
