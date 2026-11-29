package com.besha.recallai.core.model

/** What a chat may read: everything, one document (M6) or one collection (M7). Each scope has one thread. */
sealed interface ChatScope {
    data object Everything : ChatScope
    data class Document(val documentId: String) : ChatScope
    data class Collection(val collectionId: String) : ChatScope

    val documentIdOrNull: String? get() = (this as? Document)?.documentId
    val collectionIdOrNull: String? get() = (this as? Collection)?.collectionId
}

enum class ChatRole { USER, ASSISTANT }

enum class ChatMessageStatus {
    /** A question, or an answer with citations. */
    ANSWERED,

    /** Nothing in the documents answers the question. */
    NO_ANSWER,

    /** The answer broke off (network, model error). */
    FAILED,

    /** A question shown locally while its answer streams; replaced by the server's copy. */
    PENDING,
}

data class ChatMessage(
    val id: String,
    val role: ChatRole,
    val content: String,
    val citations: List<Citation>,
    val status: ChatMessageStatus,
    val createdAtMillis: Long,
)

/** Source [n] of an answer: a passage on [page] of a document, and the [snippet] the viewer highlights. */
data class Citation(
    val n: Int,
    val documentId: String,
    val documentTitle: String,
    val page: Int,
    val chunkId: String,
    val snippet: String,
)

/** What [com.besha.recallai.core.model.ChatMessage] streaming looks like to the app. */
sealed interface ChatStreamEvent {
    /** The question was saved; [sourceCount] passages are being read. */
    data class Started(val sourceCount: Int) : ChatStreamEvent

    /** More answer text (append it). */
    data class Token(val text: String) : ChatStreamEvent

    data class Answered(val message: ChatMessage) : ChatStreamEvent
    data class NoAnswer(val message: ChatMessage) : ChatStreamEvent
    data class Failed(val retryable: Boolean) : ChatStreamEvent
}

/** A rectangle on a PDF page, as fractions (0..1) of the page width and height, origin top-left. */
data class PageRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
)
