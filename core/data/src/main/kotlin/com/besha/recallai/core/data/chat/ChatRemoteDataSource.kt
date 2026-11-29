package com.besha.recallai.core.data.chat

import com.besha.recallai.core.data.network.safeSupabaseCall
import com.besha.recallai.core.domain.util.DataError
import com.besha.recallai.core.domain.util.EmptyResult
import com.besha.recallai.core.domain.util.Result
import com.besha.recallai.core.domain.util.asEmptyResult
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import javax.inject.Inject

/** `chat_sessions` / `chat_messages` through Postgrest (M6). RLS limits both to the user's rows. */
internal class ChatRemoteDataSource @Inject constructor(
    private val client: SupabaseClient,
) {
    /**
     * The thread of a scope (both ids null = Everything; at most one is set), or null when it has never been
     * used. Both columns are filtered: Everything and every collection thread all have a null document_id.
     */
    suspend fun fetchSession(
        documentId: String?,
        collectionId: String?,
    ): Result<ChatSessionDto?, DataError.Network> = safeSupabaseCall {
        client.from(SESSIONS)
            .select {
                filter {
                    if (documentId == null) exact("document_id", null) else eq("document_id", documentId)
                    if (collectionId == null) exact("collection_id", null) else eq("collection_id", collectionId)
                }
            }
            .decodeSingleOrNull<ChatSessionDto>()
    }

    suspend fun fetchMessages(sessionId: String): Result<List<ChatMessageDto>, DataError.Network> = safeSupabaseCall {
        client.from(MESSAGES)
            .select {
                filter { eq("session_id", sessionId) }
                order(column = "created_at", order = Order.ASCENDING)
            }
            .decodeList<ChatMessageDto>()
    }

    /** Messages go with it (on delete cascade). */
    suspend fun deleteSession(sessionId: String): EmptyResult<DataError.Network> = safeSupabaseCall {
        client.from(SESSIONS).delete { filter { eq("id", sessionId) } }
    }.asEmptyResult()

    private companion object {
        const val SESSIONS = "chat_sessions"
        const val MESSAGES = "chat_messages"
    }
}
