package com.besha.recallai.core.data.database

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Cached chat message (M6). [scopeKey] is the thread: [EVERYTHING_SCOPE], a document id, or
 * [COLLECTION_SCOPE_PREFIX] + a collection id (M7). Threads are
 * replaced as a whole on refresh, so there's no separate session table locally.
 */
@Entity(
    tableName = "chat_messages",
    indices = [Index(value = ["scopeKey", "createdAtMillis"])],
)
internal data class ChatMessageEntity(
    @PrimaryKey val id: String,
    val scopeKey: String,
    val role: String,
    val content: String,
    /** JSON list of CitationDto. */
    val citationsJson: String,
    val status: String,
    val createdAtMillis: Long,
) {
    companion object {
        const val EVERYTHING_SCOPE = "everything"
        const val COLLECTION_SCOPE_PREFIX = "collection:"
    }
}
