package com.besha.recallai.core.domain.repository

import com.besha.recallai.core.domain.util.DataError
import com.besha.recallai.core.domain.util.EmptyResult
import com.besha.recallai.core.model.ChatMessage
import com.besha.recallai.core.model.ChatScope
import com.besha.recallai.core.model.ChatStreamEvent
import kotlinx.coroutines.flow.Flow

/** Chat threads (M6). The server stores them; the local cache backs [observeThread]. */
interface ChatRepository {

    /** The messages of the thread for [scope], oldest first. Empty when the thread has no messages. */
    fun observeThread(scope: ChatScope): Flow<List<ChatMessage>>

    /** Pulls the thread for [scope] from the server into the cache (server wins). */
    suspend fun refreshThread(scope: ChatScope): EmptyResult<DataError.Network>

    /**
     * Asks [question] in [scope]. Emits [ChatStreamEvent.Started], then tokens, then exactly one of
     * Answered / NoAnswer / Failed, and completes. Saved messages land in [observeThread].
     */
    fun ask(scope: ChatScope, question: String): Flow<ChatStreamEvent>

    /** Deletes the thread for [scope] on the server and locally ("New chat"). */
    suspend fun startNewChat(scope: ChatScope): EmptyResult<DataError.Network>

    /** Called at sign-out. */
    suspend fun clearLocalData()
}
