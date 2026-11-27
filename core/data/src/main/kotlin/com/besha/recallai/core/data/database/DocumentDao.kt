package com.besha.recallai.core.data.database

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.besha.recallai.core.data.document.mergeServerChange
import com.besha.recallai.core.data.document.planRefresh
import kotlinx.coroutines.flow.Flow

@Dao
internal interface DocumentDao {

    @Query("SELECT * FROM documents WHERE userId = :userId ORDER BY createdAtMillis DESC")
    fun observeForUser(userId: String): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE userId = :userId")
    suspend fun getAllForUser(userId: String): List<DocumentEntity>

    @Query("SELECT * FROM documents WHERE id = :id")
    suspend fun getById(id: String): DocumentEntity?

    @Query("SELECT * FROM documents WHERE id = :id AND userId = :userId")
    fun observeById(id: String, userId: String): Flow<DocumentEntity?>

    @Upsert
    suspend fun upsert(entity: DocumentEntity)

    @Upsert
    suspend fun upsertAll(entities: List<DocumentEntity>)

    @Query("UPDATE documents SET progress = :progress WHERE id = :id")
    suspend fun updateProgress(id: String, progress: Int)

    @Query("UPDATE documents SET status = :status, progress = :progress, error = :error WHERE id = :id")
    suspend fun updateStatus(id: String, status: String, progress: Int, error: String?)

    @Query(
        "UPDATE documents SET status = :status, progress = :progress, processedPages = :processedPages, " +
            "error = NULL WHERE id = :id",
    )
    suspend fun updateProcessing(id: String, status: String, progress: Int, processedPages: Int)

    /** The summary step's own state change (requested again, or gave up), keeping the rest of the row. */
    @Query("UPDATE documents SET status = :status, progress = :progress, summaryError = :summaryError WHERE id = :id")
    suspend fun updateSummaryState(id: String, status: String, progress: Int, summaryError: String?)

    @Query("DELETE FROM documents WHERE id = :id")
    suspend fun deleteById(id: String)

    /** Applies one server change (Realtime) with the same rule as [replaceFromServer]. */
    @Transaction
    suspend fun applyServerChange(server: DocumentEntity) {
        val local = getById(server.id) ?: return // a new row: the caller refreshes instead
        upsert(mergeServerChange(local = local, server = server))
    }

    @Query("UPDATE documents SET isLocalOnly = 0 WHERE id = :id")
    suspend fun markOnServer(id: String)

    @Query("DELETE FROM documents WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<String>)

    @Query("DELETE FROM documents")
    suspend fun deleteAll()

    /** Applies the refresh rule ([planRefresh]) atomically, so a running upload can't interleave. */
    @Transaction
    suspend fun replaceFromServer(userId: String, server: List<DocumentEntity>) {
        val plan = planRefresh(local = getAllForUser(userId), server = server)
        if (plan.deleteIds.isNotEmpty()) deleteByIds(plan.deleteIds)
        if (plan.upserts.isNotEmpty()) upsertAll(plan.upserts)
    }
}
