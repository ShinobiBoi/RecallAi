package com.besha.recallai.core.data.chat

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class ChatSessionDto(
    val id: String,
    @SerialName("document_id") val documentId: String? = null,
    @SerialName("collection_id") val collectionId: String? = null,
)

@Serializable
internal data class ChatMessageDto(
    val id: String,
    @SerialName("session_id") val sessionId: String,
    val role: String,
    val content: String = "",
    val citations: List<CitationDto> = emptyList(),
    val status: String = "answered",
    @SerialName("created_at") val createdAt: String,
)

@Serializable
internal data class CitationDto(
    val n: Int,
    @SerialName("document_id") val documentId: String,
    val title: String,
    val page: Int,
    @SerialName("chunk_id") val chunkId: String,
    val snippet: String = "",
)

@Serializable
internal data class ChatRequestDto(
    val question: String,
    @SerialName("document_id") val documentId: String? = null,
    @SerialName("collection_id") val collectionId: String? = null,
)

// Server-sent events of the chat function (see supabase/functions/chat/index.ts).

@Serializable
internal data class StartEventDto(
    @SerialName("session_id") val sessionId: String,
    @SerialName("user_message_id") val userMessageId: String,
    val sources: Int = 0,
)

@Serializable
internal data class TokenEventDto(val text: String)

@Serializable
internal data class DoneEventDto(
    @SerialName("message_id") val messageId: String? = null,
    val content: String = "",
    val citations: List<CitationDto> = emptyList(),
)

@Serializable
internal data class NoAnswerEventDto(@SerialName("message_id") val messageId: String? = null)

@Serializable
internal data class ErrorEventDto(
    val retryable: Boolean = true,
    @SerialName("message_id") val messageId: String? = null,
)
