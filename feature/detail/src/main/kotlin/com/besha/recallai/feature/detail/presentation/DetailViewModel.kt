package com.besha.recallai.feature.detail.presentation

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.besha.recallai.core.designsystem.util.toUiText
import com.besha.recallai.core.domain.usecase.RetryProcessingUseCase
import com.besha.recallai.core.domain.usecase.SyncProcessingUpdatesUseCase
import com.besha.recallai.core.domain.util.onFailure
import com.besha.recallai.core.domain.util.whileCollected
import com.besha.recallai.feature.detail.domain.usecase.ObserveDocumentUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Detail for one document (M3: processing, failed and ready states). The id comes from [DetailRoute]. */
@HiltViewModel
internal class DetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    observeDocument: ObserveDocumentUseCase,
    private val retryProcessing: RetryProcessingUseCase,
    private val syncProcessingUpdates: SyncProcessingUpdatesUseCase,
) : ViewModel() {

    /** Type-safe navigation stores route arguments under their property names. */
    private val documentId: String = checkNotNull(savedStateHandle[DetailRoute.ARG_DOCUMENT_ID]) {
        "DetailRoute.documentId is missing"
    }

    private val isRetrying = MutableStateFlow(false)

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

    val state: StateFlow<DetailState> = combine(document, isRetrying) { document, retrying ->
        if (document == null) {
            DetailState(isRetrying = retrying)
        } else {
            DetailState(title = document.title, content = document.toDetailContent(), isRetrying = retrying)
        }
    }
        .whileCollected { syncProcessingUpdates() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DetailState())

    fun onAction(action: DetailAction) {
        when (action) {
            DetailAction.OnRetryClick -> retry()
        }
    }

    private fun retry() {
        if (isRetrying.value) return
        isRetrying.value = true
        viewModelScope.launch {
            val result = retryProcessing(documentId)
            // Flag first: send() waits for a collector.
            isRetrying.update { false }
            result.onFailure { error -> _events.send(DetailEvent.ShowMessage(error.toUiText())) }
        }
    }
}
