package com.besha.recallai.feature.ask.presentation

import androidx.compose.runtime.Immutable
import com.besha.recallai.core.designsystem.util.UiText
import com.besha.recallai.core.model.ChatScope
import com.besha.recallai.core.model.MarkedSegment
import com.besha.recallai.core.model.QuestionSuggestion

/**
 * The Ask tab and the document chat (M6). [isScopeLocked] = the document chat: one document, no scope chip.
 * [items] are the saved thread, then the answer being streamed or a failure that never reached the server.
 */
@Immutable
internal data class AskState(
    val scope: ChatScope = ChatScope.Everything,
    val isScopeLocked: Boolean = false,
    /** Title of the scoped document (null for Everything or a collection). */
    val documentTitle: String? = null,
    /** Name of the scoped collection (M7; null for other scopes). */
    val collectionName: String? = null,
    val documentPageCount: Int? = null,
    val items: List<ChatItemUi> = emptyList(),
    val suggestions: List<QuestionSuggestion> = emptyList(),
    /** Ready documents in the library; 0 = nothing to ask about yet. */
    val readyDocumentCount: Int = 0,
    val input: String = "",
    val isAnswering: Boolean = false,
    val isScopeSheetVisible: Boolean = false,
    val scopeOptions: List<ScopeOptionUi> = emptyList(),
    val isNewChatDialogVisible: Boolean = false,
) {
    val isThreadEmpty: Boolean get() = items.isEmpty()

    /** The scoped document's title or collection's name; null for Everything. */
    val scopeName: String? get() = documentTitle ?: collectionName
    val canSend: Boolean get() = !isAnswering && input.isNotBlank()
}

@Immutable
internal sealed interface ChatItemUi {
    val key: String

    data class Question(override val key: String, val text: String) : ChatItemUi

    data class Answer(
        override val key: String,
        /** The answer as saved, with its `[n]` markers (what Copy puts on the clipboard). */
        val text: String,
        val segments: List<MarkedSegment>,
        val citations: List<CitationUi>,
    ) : ChatItemUi

    /** [question] is what was asked, for "Search everything instead". */
    data class NoAnswer(override val key: String, val question: String?) : ChatItemUi

    /** [question] is asked again by Try again. */
    data class Failed(override val key: String, val question: String?) : ChatItemUi

    /** The answer being written: [sourceCount] is null until the passages are found. */
    data class Streaming(
        override val key: String,
        val segments: List<MarkedSegment>,
        val sourceCount: Int?,
    ) : ChatItemUi
}

/** Source [n] of an answer; tapping it opens the viewer at [page] with [snippet] highlighted. */
@Immutable
internal data class CitationUi(
    val n: Int,
    val documentId: String,
    val documentTitle: String,
    val page: Int,
    val snippet: String,
    /** The question this answer was for (shown on the viewer card). */
    val question: String?,
)

/** A row of the scope sheet: Everything, a collection (M7) or a document. */
@Immutable
internal data class ScopeOptionUi(
    val scope: ChatScope,
    /** Null for Everything. */
    val title: String?,
    val pageCount: Int?,
    /** Ready documents in a collection; null for the other rows. */
    val readyCount: Int? = null,
    /** A collection with no Ready document can't be asked (M7 decision 7). */
    val isEnabled: Boolean = true,
)

internal sealed interface AskAction {
    data class OnInputChange(val text: String) : AskAction
    data object OnSend : AskAction

    /** A suggestion was tapped: [question] is its text, asked right away. */
    data class OnSuggestionClick(val question: String) : AskAction
    data class OnRetry(val question: String) : AskAction
    data object OnScopeClick : AskAction
    data object OnScopeDismiss : AskAction
    data class OnScopeApply(val scope: ChatScope) : AskAction
    data object OnNewChatClick : AskAction
    data object OnNewChatConfirm : AskAction
    data object OnNewChatDismiss : AskAction
}

internal sealed interface AskEvent {
    data class ShowMessage(val message: UiText) : AskEvent
}
