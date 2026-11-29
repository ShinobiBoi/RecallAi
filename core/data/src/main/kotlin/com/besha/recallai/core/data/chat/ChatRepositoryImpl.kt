package com.besha.recallai.core.data.chat

import com.besha.recallai.core.data.database.ChatDao
import com.besha.recallai.core.data.database.ChatMessageEntity
import com.besha.recallai.core.data.log.DataLog
import com.besha.recallai.core.domain.repository.ChatRepository
import com.besha.recallai.core.domain.util.DataError
import com.besha.recallai.core.domain.util.EmptyResult
import com.besha.recallai.core.domain.util.Result
import com.besha.recallai.core.model.ChatMessage
import com.besha.recallai.core.model.ChatMessageStatus
import com.besha.recallai.core.model.ChatRole
import com.besha.recallai.core.model.ChatScope
import com.besha.recallai.core.model.ChatStreamEvent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.time.Clock
import java.util.UUID
import javax.inject.Inject

/**
 * Supabase is the source of truth; Room caches each thread (PLAN §5). While an answer streams, the question
 * is a local `pending` row and the tokens only go to the caller. When the stream ends, the thread is pulled
 * from the server, which replaces the pending row with the saved messages.
 */
internal class ChatRepositoryImpl @Inject constructor(
    private val remote: ChatRemoteDataSource,
    private val streamSource: ChatStreamDataSource,
    private val dao: ChatDao,
    private val clock: Clock,
) : ChatRepository {

    private val json = Json { ignoreUnknownKeys = true }

    override fun observeThread(scope: ChatScope): Flow<List<ChatMessage>> =
        dao.observeThread(scope.key).map { rows -> rows.map { it.toChatMessage() } }

    override suspend fun refreshThread(scope: ChatScope): EmptyResult<DataError.Network> {
        val session = when (val result = remote.fetchSession(scope.documentIdOrNull, scope.collectionIdOrNull)) {
            is Result.Error -> return result
            is Result.Success -> result.data
        }
        if (session == null) {
            dao.replaceThread(scope.key, emptyList())
            return Result.Success(Unit)
        }
        return when (val messages = remote.fetchMessages(session.id)) {
            is Result.Error -> messages
            is Result.Success -> {
                dao.replaceThread(scope.key, messages.data.map { it.toEntity(scope) })
                Result.Success(Unit)
            }
        }
    }

    override fun ask(scope: ChatScope, question: String): Flow<ChatStreamEvent> = flow {
        val pending = ChatMessageEntity(
            id = "$PENDING_PREFIX${UUID.randomUUID()}",
            scopeKey = scope.key,
            role = ROLE_USER,
            content = question.trim(),
            citationsJson = "[]",
            status = STATUS_PENDING,
            createdAtMillis = clock.millis(),
        )
        dao.upsert(listOf(pending))
        var finished = false
        try {
            streamSource.stream(question.trim(), scope.documentIdOrNull, scope.collectionIdOrNull).collect { event ->
                val mapped = event.toStreamEvent(scope, pending) ?: return@collect
                if (mapped is ChatStreamEvent.Answered || mapped is ChatStreamEvent.NoAnswer) {
                    finished = true
                    // Shown right away; the refresh below brings the server's ids and timestamps.
                    saveLocally(scope, pending, mapped)
                }
                if (mapped is ChatStreamEvent.Failed) finished = true
                emit(mapped)
            }
            if (!finished) {
                DataLog.w(DataLog.NET, "chat stream ended without a result")
                finished = true
                emit(ChatStreamEvent.Failed(retryable = true))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: ChatStreamException) {
            if (!finished) emit(ChatStreamEvent.Failed(retryable = e.error.isRetryable()))
        } finally {
            withContext(NonCancellable) {
                dao.delete(pending.id)
                // The server saves both messages even when the app stopped listening.
                refreshThread(scope)
            }
        }
    }

    override suspend fun startNewChat(scope: ChatScope): EmptyResult<DataError.Network> {
        val session = when (val result = remote.fetchSession(scope.documentIdOrNull, scope.collectionIdOrNull)) {
            is Result.Error -> return result
            is Result.Success -> result.data
        }
        if (session != null) {
            val deleted = remote.deleteSession(session.id)
            if (deleted is Result.Error) return deleted
        }
        dao.deleteScope(scope.key)
        return Result.Success(Unit)
    }

    override suspend fun clearLocalData() {
        dao.deleteAll()
    }

    private suspend fun saveLocally(scope: ChatScope, pending: ChatMessageEntity, event: ChatStreamEvent) {
        val answer = when (event) {
            is ChatStreamEvent.Answered -> event.message
            is ChatStreamEvent.NoAnswer -> event.message
            else -> return
        }
        val question = pending.copy(id = "$LOCAL_PREFIX${pending.id}", status = STATUS_ANSWERED)
        val reply = ChatMessageEntity(
            id = answer.id,
            scopeKey = scope.key,
            role = ROLE_ASSISTANT,
            content = answer.content,
            citationsJson = answer.citations.map {
                CitationDto(it.n, it.documentId, it.documentTitle, it.page, it.chunkId, it.snippet)
            }.toJson(),
            status = if (event is ChatStreamEvent.NoAnswer) STATUS_NO_ANSWER else STATUS_ANSWERED,
            createdAtMillis = pending.createdAtMillis + 1,
        )
        dao.replacePending(pending.id, listOf(question, reply))
    }

    /** Null for events the app doesn't need (unknown names, unreadable data). */
    private fun SseEvent.toStreamEvent(scope: ChatScope, pending: ChatMessageEntity): ChatStreamEvent? = runCatching {
        when (name) {
            "start" -> ChatStreamEvent.Started(json.decodeFromString(StartEventDto.serializer(), data).sources)
            "token" -> ChatStreamEvent.Token(json.decodeFromString(TokenEventDto.serializer(), data).text)
            "done" -> {
                val done = json.decodeFromString(DoneEventDto.serializer(), data)
                ChatStreamEvent.Answered(
                    ChatMessage(
                        id = done.messageId ?: "$LOCAL_PREFIX${UUID.randomUUID()}",
                        role = ChatRole.ASSISTANT,
                        content = done.content,
                        citations = done.citations.map { it.toCitation() }.sortedBy { it.n },
                        status = ChatMessageStatus.ANSWERED,
                        createdAtMillis = pending.createdAtMillis + 1,
                    ),
                )
            }
            "no_answer" -> {
                val noAnswer = json.decodeFromString(NoAnswerEventDto.serializer(), data)
                ChatStreamEvent.NoAnswer(
                    ChatMessage(
                        id = noAnswer.messageId ?: "$LOCAL_PREFIX${UUID.randomUUID()}",
                        role = ChatRole.ASSISTANT,
                        content = "",
                        citations = emptyList(),
                        status = ChatMessageStatus.NO_ANSWER,
                        createdAtMillis = pending.createdAtMillis + 1,
                    ),
                )
            }
            "error" -> ChatStreamEvent.Failed(json.decodeFromString(ErrorEventDto.serializer(), data).retryable)
            else -> null
        }
    }.onFailure { DataLog.w(DataLog.NET, "Unreadable chat event '$name' for ${scope.key}: ${it.message}") }
        .getOrNull()

    private fun DataError.Network.isRetryable() = this != DataError.Network.BAD_REQUEST &&
        this != DataError.Network.NOT_FOUND && this != DataError.Network.CONFLICT

    private companion object {
        const val PENDING_PREFIX = "pending-"
        const val LOCAL_PREFIX = "local-"
    }
}
