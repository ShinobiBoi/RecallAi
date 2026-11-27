package com.besha.recallai.feature.ask.presentation

import com.besha.recallai.core.model.ChatMessage
import com.besha.recallai.core.model.ChatMessageStatus
import com.besha.recallai.core.model.ChatRole
import com.besha.recallai.core.model.markedSegments

/** The answer being written, held by the ViewModel (tokens never go through the cache). */
internal data class StreamingAnswer(
    val text: String = "",
    val sourceCount: Int? = null,
)

/** A question whose answer failed before the server saved anything (offline). */
internal data class LocalFailure(val question: String)

/**
 * Saved thread first, then the streaming answer or the local failure. Each assistant item knows the
 * question before it (for Try again, "Search everything instead" and the viewer card).
 */
internal fun buildChatItems(
    thread: List<ChatMessage>,
    streaming: StreamingAnswer?,
    localFailure: LocalFailure?,
): List<ChatItemUi> {
    val items = mutableListOf<ChatItemUi>()
    var lastQuestion: String? = null
    for (message in thread) {
        if (message.role == ChatRole.USER) {
            lastQuestion = message.content
            items += ChatItemUi.Question(key = message.id, text = message.content)
            continue
        }
        items += when (message.status) {
            ChatMessageStatus.NO_ANSWER -> ChatItemUi.NoAnswer(message.id, lastQuestion)
            ChatMessageStatus.FAILED -> ChatItemUi.Failed(message.id, lastQuestion)
            else -> ChatItemUi.Answer(
                key = message.id,
                text = message.content,
                segments = markedSegments(message.content, message.citations.maxOfOrNull { it.n } ?: 0),
                citations = message.citations.map { citation ->
                    CitationUi(
                        n = citation.n,
                        documentId = citation.documentId,
                        documentTitle = citation.documentTitle,
                        page = citation.page,
                        snippet = citation.snippet,
                        question = lastQuestion,
                    )
                },
            )
        }
    }
    if (streaming != null) {
        items += ChatItemUi.Streaming(
            key = STREAMING_KEY,
            segments = markedSegments(streaming.text, streaming.sourceCount ?: 0),
            sourceCount = streaming.sourceCount,
        )
    } else if (localFailure != null && !thread.endsWithFailureOf(localFailure.question)) {
        items += ChatItemUi.Question(key = LOCAL_QUESTION_KEY, text = localFailure.question)
        items += ChatItemUi.Failed(key = LOCAL_FAILED_KEY, question = localFailure.question)
    }
    return items
}

/** The server saved the failed attempt after all: its own items already show it. */
private fun List<ChatMessage>.endsWithFailureOf(question: String): Boolean {
    if (size < 2) return false
    val reply = this[lastIndex]
    val asked = this[lastIndex - 1]
    return reply.role == ChatRole.ASSISTANT && reply.status == ChatMessageStatus.FAILED &&
        asked.role == ChatRole.USER && asked.content == question
}

private const val STREAMING_KEY = "streaming"
private const val LOCAL_QUESTION_KEY = "local-question"
private const val LOCAL_FAILED_KEY = "local-failed"
