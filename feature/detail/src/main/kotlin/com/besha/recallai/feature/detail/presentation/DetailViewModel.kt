package com.besha.recallai.feature.detail.presentation

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.besha.recallai.core.designsystem.util.toUiText
import com.besha.recallai.core.domain.usecase.CreateCollectionUseCase
import com.besha.recallai.core.domain.usecase.GetQuestionSuggestionsUseCase
import com.besha.recallai.core.domain.usecase.GetRelativeTimeUseCase
import com.besha.recallai.core.domain.usecase.ObserveChatThreadUseCase
import com.besha.recallai.core.domain.usecase.ObserveCollectionsUseCase
import com.besha.recallai.core.domain.usecase.RetryProcessingUseCase
import com.besha.recallai.core.domain.usecase.SyncProcessingUpdatesUseCase
import com.besha.recallai.core.domain.util.CollectionError
import com.besha.recallai.core.domain.util.Result
import com.besha.recallai.core.domain.util.onFailure
import com.besha.recallai.core.domain.util.whileCollected
import com.besha.recallai.core.model.ChatScope
import com.besha.recallai.feature.detail.domain.usecase.DeleteDocumentUseCase
import com.besha.recallai.feature.detail.domain.usecase.GenerateSummaryUseCase
import com.besha.recallai.feature.detail.domain.usecase.GetLocalDateUseCase
import com.besha.recallai.feature.detail.domain.usecase.ObserveDocumentUseCase
import com.besha.recallai.feature.detail.domain.usecase.SetDocumentCollectionsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Detail for one document: processing, failed, and the Summary / Details tabs. The id comes from [DetailRoute]. */
@HiltViewModel
internal class DetailViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    observeDocument: ObserveDocumentUseCase,
    private val retryProcessing: RetryProcessingUseCase,
    private val syncProcessingUpdates: SyncProcessingUpdatesUseCase,
    private val generateSummary: GenerateSummaryUseCase,
    private val deleteDocument: DeleteDocumentUseCase,
    private val getRelativeTime: GetRelativeTimeUseCase,
    private val getLocalDate: GetLocalDateUseCase,
    observeChatThread: ObserveChatThreadUseCase,
    private val getSuggestions: GetQuestionSuggestionsUseCase,
    observeCollections: ObserveCollectionsUseCase,
    private val createCollection: CreateCollectionUseCase,
    private val setDocumentCollections: SetDocumentCollectionsUseCase,
) : ViewModel() {

    /** Type-safe navigation stores route arguments under their property names. */
    private val documentId: String = checkNotNull(savedStateHandle[DetailRoute.ARG_DOCUMENT_ID]) {
        "DetailRoute.documentId is missing"
    }

    /** Screen-only flags; the document itself comes from the cache. */
    private val ui = MutableStateFlow(
        DetailState(
            selectedTab = savedStateHandle.get<String>(KEY_TAB)
                ?.let { name -> DetailTab.entries.firstOrNull { it.name == name } }
                ?: DetailTab.SUMMARY,
        ),
    )

    /**
     * Leave only after the document was seen and then disappeared (deleted, signed out). A null before
     * that may just be the session still loading after process death, so it keeps showing Loading.
     */
    private var hasSeenDocument = false
    private var hasSentGone = false

    private val _events = Channel<DetailEvent>()
    val events = _events.receiveAsFlow()

    private val document = observeDocument(documentId).onEach { document ->
        if (document != null) {
            hasSeenDocument = true
        } else if (hasSeenDocument && !hasSentGone) {
            hasSentGone = true
            _events.send(DetailEvent.DocumentGone)
        }
    }

    private val chatMessageCount = observeChatThread(ChatScope.Document(documentId)).map { it.size }

    val state: StateFlow<DetailState> = combine(
        document,
        ui,
        chatMessageCount,
        observeCollections(),
    ) { document, ui, messageCount, collections ->
        if (document == null) {
            ui.copy(title = "", content = DetailContent.Loading)
        } else {
            ui.copy(
                title = document.title,
                collections = collections.sortedBy { it.name.lowercase() }
                    .map { DocumentCollectionUi(it.id, it.name, isMember = it.contains(document.id)) },
                askSuggestions = getSuggestions(ChatScope.Document(document.id), listOf(document)),
                chatMessageCount = messageCount,
                content = document.toDetailContent(
                    addedAt = getRelativeTime(document.createdAtMillis),
                    addedOn = getLocalDate(document.createdAtMillis),
                ),
            )
        }
    }
        .whileCollected { syncProcessingUpdates() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ui.value)

    fun onAction(action: DetailAction) {
        when (action) {
            DetailAction.OnRetryClick -> retry()
            is DetailAction.OnTabSelect -> {
                savedStateHandle[KEY_TAB] = action.tab.name
                ui.update { it.copy(selectedTab = action.tab) }
            }
            DetailAction.OnGenerateSummaryClick -> requestSummary()
            DetailAction.OnDeleteClick -> ui.update { it.copy(isDeleteDialogVisible = true) }
            DetailAction.OnDeleteDismiss -> ui.update { it.copy(isDeleteDialogVisible = false) }
            DetailAction.OnDeleteConfirm -> delete()
            is DetailAction.OnAskInputChange -> ui.update { it.copy(askInput = action.text) }
            DetailAction.OnAskSent -> ui.update { it.copy(askInput = "") }
            DetailAction.OnCollectionsClick -> ui.update {
                it.copy(
                    isCollectionsSheetVisible = true,
                    collectionsSelection = state.value.memberCollections.mapTo(HashSet()) { c -> c.id },
                )
            }
            is DetailAction.OnCollectionToggle -> ui.update {
                val selection = it.collectionsSelection
                val id = action.collectionId
                it.copy(collectionsSelection = if (id in selection) selection - id else selection + id)
            }
            DetailAction.OnCollectionsDismiss -> ui.update { it.copy(isCollectionsSheetVisible = false) }
            DetailAction.OnCollectionsConfirm -> saveCollections()
            DetailAction.OnNewCollectionClick -> ui.update { it.copy(newCollectionDialog = NewCollectionDialogUi("")) }
            is DetailAction.OnNewCollectionNameChange -> ui.update {
                it.copy(newCollectionDialog = it.newCollectionDialog?.copy(name = action.name, error = null))
            }
            DetailAction.OnNewCollectionDismiss -> ui.update { it.copy(newCollectionDialog = null) }
            DetailAction.OnNewCollectionConfirm -> createAndSelect()
        }
    }

    private fun saveCollections() {
        if (ui.value.isSavingCollections) return
        val selection = ui.value.collectionsSelection
        ui.update { it.copy(isSavingCollections = true) }
        viewModelScope.launch {
            val result = setDocumentCollections(documentId, selection)
            ui.update {
                it.copy(
                    isSavingCollections = false,
                    // On failure the sheet stays open with the ticks, to try again.
                    isCollectionsSheetVisible = result is Result.Error,
                )
            }
            result.onFailure { error -> _events.send(DetailEvent.ShowMessage(error.toUiText())) }
        }
    }

    /** A collection made from the sheet starts ticked; nothing is saved for this document until Done. */
    private fun createAndSelect() {
        val dialog = ui.value.newCollectionDialog ?: return
        if (dialog.isSaving) return
        ui.update { it.copy(newCollectionDialog = dialog.copy(isSaving = true, error = null)) }
        viewModelScope.launch {
            when (val result = createCollection(dialog.name)) {
                is Result.Success -> ui.update {
                    it.copy(newCollectionDialog = null, collectionsSelection = it.collectionsSelection + result.data.id)
                }
                is Result.Error -> {
                    val error = result.error
                    ui.update {
                        it.copy(
                            newCollectionDialog = it.newCollectionDialog?.copy(
                                isSaving = false,
                                error = (error as? CollectionError.Name)?.error?.toUiText(),
                            ),
                        )
                    }
                    if (error is CollectionError.Data) _events.send(DetailEvent.ShowMessage(error.toUiText()))
                }
            }
        }
    }

    private fun retry() {
        if (ui.value.isRetrying) return
        ui.update { it.copy(isRetrying = true) }
        viewModelScope.launch {
            val result = retryProcessing(documentId)
            // Flag first: send() waits for a collector.
            ui.update { it.copy(isRetrying = false) }
            result.onFailure { error -> _events.send(DetailEvent.ShowMessage(error.toUiText())) }
        }
    }

    private fun requestSummary() {
        if (ui.value.isRequestingSummary) return
        ui.update { it.copy(isRequestingSummary = true) }
        viewModelScope.launch {
            val result = generateSummary(documentId)
            ui.update { it.copy(isRequestingSummary = false) }
            result.onFailure { error -> _events.send(DetailEvent.ShowMessage(error.toUiText())) }
        }
    }

    /** On success the cached row disappears and [document] sends [DetailEvent.DocumentGone]. */
    private fun delete() {
        if (ui.value.isDeleting) return
        ui.update { it.copy(isDeleting = true, isDeleteDialogVisible = false) }
        viewModelScope.launch {
            // On success the spinner stays until the screen leaves.
            deleteDocument(documentId).onFailure { error ->
                ui.update { it.copy(isDeleting = false) }
                _events.send(DetailEvent.ShowMessage(error.toUiText()))
            }
        }
    }

    private companion object {
        const val KEY_TAB = "detail_tab"
    }
}
