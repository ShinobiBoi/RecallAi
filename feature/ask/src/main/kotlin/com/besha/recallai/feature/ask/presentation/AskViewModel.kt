package com.besha.recallai.feature.ask.presentation

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.besha.recallai.core.designsystem.util.toUiText
import com.besha.recallai.core.domain.usecase.GetQuestionSuggestionsUseCase
import com.besha.recallai.core.domain.usecase.ObserveChatThreadUseCase
import com.besha.recallai.core.domain.util.onFailure
import com.besha.recallai.core.model.ChatScope
import com.besha.recallai.core.model.ChatStreamEvent
import com.besha.recallai.core.model.DocumentStatus
import com.besha.recallai.feature.ask.domain.usecase.AskQuestionUseCase
import com.besha.recallai.feature.ask.domain.usecase.ObserveLibraryUseCase
import com.besha.recallai.feature.ask.domain.usecase.RefreshChatUseCase
import com.besha.recallai.feature.ask.domain.usecase.StartNewChatUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * One chat thread (M6): the Ask tab ([AskRoute], scope chosen in the sheet) or a document chat
 * ([DocumentChatRoute], scope locked). Tokens of the answer being written live only here; saved messages
 * come from the cache. Leaving the screen stops listening, but the server still finishes and saves the answer.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
internal class AskViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    observeChatThread: ObserveChatThreadUseCase,
    observeLibrary: ObserveLibraryUseCase,
    private val getSuggestions: GetQuestionSuggestionsUseCase,
    private val askQuestion: AskQuestionUseCase,
    private val refreshChat: RefreshChatUseCase,
    private val startNewChat: StartNewChatUseCase,
) : ViewModel() {

    private val lockedDocumentId: String? = savedStateHandle[ARG_DOCUMENT_ID]
    private val initialQuestion: String? = savedStateHandle.get<String>(ARG_QUESTION)?.takeIf { it.isNotBlank() }

    private data class Ui(
        val scope: ChatScope,
        val input: String,
        val streaming: StreamingAnswer? = null,
        val localFailure: LocalFailure? = null,
        val isScopeSheetVisible: Boolean = false,
        val isNewChatDialogVisible: Boolean = false,
    )

    private val ui = MutableStateFlow(
        Ui(
            scope = when {
                lockedDocumentId != null -> ChatScope.Document(lockedDocumentId)
                // "Search everything instead" always lands in the Everything thread.
                initialQuestion != null -> ChatScope.Everything
                else -> savedStateHandle.get<String>(KEY_SCOPE)?.toScope() ?: ChatScope.Everything
            },
            input = savedStateHandle.get<String>(KEY_INPUT).orEmpty(),
        ),
    )

    private val _events = Channel<AskEvent>()
    val events = _events.receiveAsFlow()

    private var answerJob: Job? = null

    private val thread = ui.map { it.scope }.distinctUntilChanged().flatMapLatest { observeChatThread(it) }

    val state: StateFlow<AskState> = combine(ui, thread, observeLibrary()) { ui, thread, documents ->
        val ready = documents.filter { it.status == DocumentStatus.READY }
        val scopedDocument = ui.scope.documentIdOrNull?.let { id -> documents.firstOrNull { it.id == id } }
        AskState(
            scope = ui.scope,
            isScopeLocked = lockedDocumentId != null,
            documentTitle = scopedDocument?.title,
            documentPageCount = scopedDocument?.pageCount,
            items = buildChatItems(thread, ui.streaming, ui.localFailure),
            suggestions = getSuggestions(ui.scope, documents),
            readyDocumentCount = ready.size,
            input = ui.input,
            isAnswering = ui.streaming != null,
            isScopeSheetVisible = ui.isScopeSheetVisible,
            scopeOptions = listOf(ScopeOptionUi(ChatScope.Everything, title = null, pageCount = null)) +
                ready.map { ScopeOptionUi(ChatScope.Document(it.id), it.title, it.pageCount) },
            isNewChatDialogVisible = ui.isNewChatDialogVisible,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AskState(scope = ui.value.scope))

    init {
        refresh(ui.value.scope)
        if (initialQuestion != null && savedStateHandle.get<Boolean>(KEY_INITIAL_SENT) != true) {
            savedStateHandle[KEY_INITIAL_SENT] = true
            ask(initialQuestion)
        }
    }

    fun onAction(action: AskAction) {
        when (action) {
            is AskAction.OnInputChange -> setInput(action.text)
            AskAction.OnSend -> {
                val question = ui.value.input.trim()
                if (question.isNotEmpty() && ask(question)) setInput("")
            }
            is AskAction.OnSuggestionClick -> ask(action.question)
            is AskAction.OnRetry -> ask(action.question)
            AskAction.OnScopeClick -> if (lockedDocumentId == null) {
                ui.update { it.copy(isScopeSheetVisible = true) }
            }
            AskAction.OnScopeDismiss -> ui.update { it.copy(isScopeSheetVisible = false) }
            is AskAction.OnScopeApply -> applyScope(action.scope)
            AskAction.OnNewChatClick -> ui.update { it.copy(isNewChatDialogVisible = true) }
            AskAction.OnNewChatDismiss -> ui.update { it.copy(isNewChatDialogVisible = false) }
            AskAction.OnNewChatConfirm -> newChat()
        }
    }

    private fun setInput(text: String) {
        savedStateHandle[KEY_INPUT] = text
        ui.update { it.copy(input = text) }
    }

    /** False when an answer is still being written: one question at a time. */
    private fun ask(rawQuestion: String): Boolean {
        val question = rawQuestion.trim()
        if (question.isEmpty() || ui.value.streaming != null) return false
        val scope = ui.value.scope
        ui.update { it.copy(streaming = StreamingAnswer(), localFailure = null) }
        answerJob = viewModelScope.launch {
            var ended = false
            askQuestion(scope, question).collect { event ->
                when (event) {
                    is ChatStreamEvent.Started -> ui.update { state ->
                        state.copy(streaming = state.streaming?.copy(sourceCount = event.sourceCount))
                    }
                    is ChatStreamEvent.Token -> ui.update { state ->
                        state.copy(streaming = state.streaming?.let { it.copy(text = it.text + event.text) })
                    }
                    is ChatStreamEvent.Answered, is ChatStreamEvent.NoAnswer -> {
                        ended = true
                        ui.update { it.copy(streaming = null) }
                    }
                    is ChatStreamEvent.Failed -> {
                        ended = true
                        ui.update { it.copy(streaming = null, localFailure = LocalFailure(question)) }
                    }
                }
            }
            if (!ended) ui.update { it.copy(streaming = null, localFailure = LocalFailure(question)) }
        }
        return true
    }

    private fun applyScope(scope: ChatScope) {
        if (lockedDocumentId != null) return
        val changed = scope != ui.value.scope
        if (changed) {
            answerJob?.cancel()
            savedStateHandle[KEY_SCOPE] = scope.toKey()
        }
        ui.update {
            if (changed) {
                it.copy(scope = scope, isScopeSheetVisible = false, streaming = null, localFailure = null)
            } else {
                it.copy(isScopeSheetVisible = false)
            }
        }
        if (changed) refresh(scope)
    }

    private fun newChat() {
        val scope = ui.value.scope
        answerJob?.cancel()
        ui.update { it.copy(isNewChatDialogVisible = false, streaming = null, localFailure = null) }
        viewModelScope.launch {
            startNewChat(scope).onFailure { error -> _events.send(AskEvent.ShowMessage(error.toUiText())) }
        }
    }

    /** Silent: the cached thread still shows when offline. */
    private fun refresh(scope: ChatScope) {
        viewModelScope.launch { refreshChat(scope) }
    }

    private fun ChatScope.toKey(): String = documentIdOrNull ?: EVERYTHING_KEY

    private fun String.toScope(): ChatScope = if (this == EVERYTHING_KEY) ChatScope.Everything else ChatScope.Document(this)

    private companion object {
        const val KEY_SCOPE = "ask_scope"
        const val KEY_INPUT = "ask_input"
        const val KEY_INITIAL_SENT = "ask_initial_sent"
        const val EVERYTHING_KEY = "everything"
    }
}
