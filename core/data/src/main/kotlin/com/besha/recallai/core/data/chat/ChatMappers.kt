package com.besha.recallai.core.data.chat

import com.besha.recallai.core.data.database.ChatMessageEntity
import com.besha.recallai.core.data.document.parseTimestampMillis
import com.besha.recallai.core.data.log.DataLog
import com.besha.recallai.core.model.ChatMessage
import com.besha.recallai.core.model.ChatMessageStatus
import com.besha.recallai.core.model.ChatRole
import com.besha.recallai.core.model.ChatScope
import com.besha.recallai.core.model.Citation
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

internal const val STATUS_ANSWERED = "answered"
internal const val STATUS_NO_ANSWER = "no_answer"
internal const val STATUS_FAILED = "failed"
internal const val STATUS_PENDING = "pending"
internal const val ROLE_USER = "user"
internal const val ROLE_ASSISTANT = "assistant"

private val json = Json { ignoreUnknownKeys = true }
private val citationsSerializer = ListSerializer(CitationDto.serializer())

internal val ChatScope.key: String
    get() = when (this) {
        ChatScope.Everything -> ChatMessageEntity.EVERYTHING_SCOPE
        is ChatScope.Document -> documentId
        is ChatScope.Collection -> collectionScopeKey(collectionId)
    }

/** A collection's thread in the cache; prefixed so it can't collide with a document id. */
internal fun collectionScopeKey(collectionId: String): String = "${ChatMessageEntity.COLLECTION_SCOPE_PREFIX}$collectionId"

internal fun List<CitationDto>.toJson(): String = json.encodeToString(citationsSerializer, this)

internal fun String.toCitationDtos(): List<CitationDto> =
    runCatching { json.decodeFromString(citationsSerializer, this) }
        .onFailure { DataLog.w(DataLog.NET, "Unreadable chat citations JSON: ${it.message}") }
        .getOrDefault(emptyList())

internal fun ChatMessageDto.toEntity(scope: ChatScope) = ChatMessageEntity(
    id = id,
    scopeKey = scope.key,
    role = role,
    content = content,
    citationsJson = citations.toJson(),
    status = status,
    createdAtMillis = parseTimestampMillis(createdAt),
)

internal fun ChatMessageEntity.toChatMessage() = ChatMessage(
    id = id,
    role = if (role == ROLE_ASSISTANT) ChatRole.ASSISTANT else ChatRole.USER,
    content = content,
    citations = citationsJson.toCitationDtos().map { it.toCitation() }.sortedBy { it.n },
    status = when (status) {
        STATUS_NO_ANSWER -> ChatMessageStatus.NO_ANSWER
        STATUS_FAILED -> ChatMessageStatus.FAILED
        STATUS_PENDING -> ChatMessageStatus.PENDING
        else -> ChatMessageStatus.ANSWERED
    },
    createdAtMillis = createdAtMillis,
)

internal fun CitationDto.toCitation() = Citation(
    n = n,
    documentId = documentId,
    documentTitle = title,
    page = page,
    chunkId = chunkId,
    snippet = snippet,
)
