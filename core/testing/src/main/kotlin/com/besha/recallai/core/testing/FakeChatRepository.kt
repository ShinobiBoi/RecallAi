package com.besha.recallai.core.testing

import com.besha.recallai.core.domain.repository.ChatRepository
import com.besha.recallai.core.domain.util.DataError
import com.besha.recallai.core.domain.util.EmptyResult
import com.besha.recallai.core.domain.util.Result
import com.besha.recallai.core.model.ChatMessage
import com.besha.recallai.core.model.ChatScope
import com.besha.recallai.core.model.ChatStreamEvent
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow

class FakeChatRepository : ChatRepository {

    val threads = MutableStateFlow<Map<ChatScope, List<ChatMessage>>>(emptyMap())

    /** Each ask gets a fresh channel; a test sends events into [streams] and closes it to end the stream. */
    val streams = mutableListOf<Channel<ChatStreamEvent>>()
    val asked = mutableListOf<Pair<ChatScope, String>>()
    val refreshed = mutableListOf<ChatScope>()
    val newChats = mutableListOf<ChatScope>()
    var refreshResult: EmptyResult<DataError.Network> = Result.Success(Unit)
    var newChatResult: EmptyResult<DataError.Network> = Result.Success(Unit)
    var clearLocalDataCalls = 0
        private set

    fun setThread(scope: ChatScope, messages: List<ChatMessage>) {
        threads.value = threads.value + (scope to messages)
    }

    override fun observeThread(scope: ChatScope): Flow<List<ChatMessage>> =
        threads.map { it[scope].orEmpty() }

    override suspend fun refreshThread(scope: ChatScope): EmptyResult<DataError.Network> {
        refreshed += scope
        return refreshResult
    }

    override fun ask(scope: ChatScope, question: String): Flow<ChatStreamEvent> {
        asked += scope to question
        val channel = Channel<ChatStreamEvent>(Channel.UNLIMITED)
        streams += channel
        return channel.receiveAsFlow()
    }

    override suspend fun startNewChat(scope: ChatScope): EmptyResult<DataError.Network> {
        newChats += scope
        if (newChatResult is Result.Success) threads.value = threads.value - scope
        return newChatResult
    }

    override suspend fun clearLocalData() {
        clearLocalDataCalls++
        threads.value = emptyMap()
    }
}
