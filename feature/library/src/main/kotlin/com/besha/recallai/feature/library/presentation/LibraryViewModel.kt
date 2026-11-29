package com.besha.recallai.feature.library.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.besha.recallai.core.designsystem.util.initialGrapheme
import com.besha.recallai.core.designsystem.util.toUiText
import com.besha.recallai.core.domain.usecase.GetRelativeTimeUseCase
import com.besha.recallai.core.domain.usecase.ObserveAuthStateUseCase
import com.besha.recallai.core.domain.usecase.ObserveCollectionsUseCase
import com.besha.recallai.core.domain.usecase.RefreshCollectionsUseCase
import com.besha.recallai.core.domain.usecase.RetryProcessingUseCase
import com.besha.recallai.core.domain.usecase.SyncProcessingUpdatesUseCase
import com.besha.recallai.core.domain.util.onFailure
import com.besha.recallai.core.domain.util.whileCollected
import com.besha.recallai.core.model.AuthState
import com.besha.recallai.core.model.Document
import com.besha.recallai.core.model.DocumentStatus
import com.besha.recallai.core.model.User
import com.besha.recallai.feature.library.domain.usecase.GetTimeOfDayUseCase
import com.besha.recallai.feature.library.domain.usecase.ObserveDocumentsUseCase
import com.besha.recallai.feature.library.domain.usecase.RefreshDocumentsUseCase
import com.besha.recallai.feature.library.domain.usecase.UploadPdfUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * The project's worked MVI example (PLAN §4): Room-backed documents + the signed-in user + local
 * UI flags are combined into one [LibraryState]; user intents arrive through [onAction]; one-off
 * messages go out through [events].
 */
@HiltViewModel
internal class LibraryViewModel @Inject constructor(
    observeAuthState: ObserveAuthStateUseCase,
    observeDocuments: ObserveDocumentsUseCase,
    private val refreshDocuments: RefreshDocumentsUseCase,
    private val uploadPdf: UploadPdfUseCase,
    private val retryProcessing: RetryProcessingUseCase,
    private val syncProcessingUpdates: SyncProcessingUpdatesUseCase,
    private val getRelativeTime: GetRelativeTimeUseCase,
    private val getTimeOfDay: GetTimeOfDayUseCase,
    observeCollections: ObserveCollectionsUseCase,
    private val refreshCollections: RefreshCollectionsUseCase,
) : ViewModel() {

    /** Flags owned by this screen. [hasRefreshedOnce] ends the first-load skeleton even if the refresh failed. */
    private data class UiFlags(
        val hasRefreshedOnce: Boolean = false,
        val isRefreshing: Boolean = false,
        val isAddSheetOpen: Boolean = false,
        val isImporting: Boolean = false,
        val retryingIds: Set<String> = emptySet(),
    )

    private val flags = MutableStateFlow(UiFlags())

    /** null until the cache has emitted once. */
    private val documents = observeDocuments()
        .map<List<Document>, List<Document>?> { it }
        .onStart { emit(null) }

    val state: StateFlow<LibraryState> = combine(
        observeAuthState(),
        documents,
        flags,
        observeCollections(),
    ) { auth, docs, ui, collections ->
        val user = (auth as? AuthState.SignedIn)?.user
        val rows = docs.orEmpty().map { it.toUi(isRetrying = it.id in ui.retryingIds) }
        LibraryState(
            timeOfDay = getTimeOfDay(),
            firstName = user?.firstName(),
            avatarInitial = user?.avatarInitial().orEmpty(),
            processing = rows.filter { it.status.isInProgress },
            needsAttention = rows.filter { it.status == DocumentStatus.FAILED },
            recent = rows.filter { it.status == DocumentStatus.READY },
            isLoading = docs == null || (docs.isEmpty() && !ui.hasRefreshedOnce),
            isRefreshing = ui.isRefreshing,
            isAddSheetOpen = ui.isAddSheetOpen,
            isImporting = ui.isImporting,
            collections = collections.map { CollectionCardUi(it.id, it.name, it.documentCount) },
        )
    }
        // Live processing status only while the screen observes the state.
        .whileCollected { syncProcessingUpdates() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryState())

    private val _events = Channel<LibraryEvent>()
    val events = _events.receiveAsFlow()

    init {
        refresh(isUserInitiated = false)
    }

    fun onAction(action: LibraryAction) {
        when (action) {
            LibraryAction.OnRefresh -> refresh(isUserInitiated = true)
            LibraryAction.OnAddClick -> flags.update { it.copy(isAddSheetOpen = true) }
            LibraryAction.OnAddSheetDismiss -> flags.update { it.copy(isAddSheetOpen = false) }
            is LibraryAction.OnPdfPicked -> import(action.uri)
            is LibraryAction.OnRetryClick -> retry(action.documentId)
        }
    }

    private fun retry(documentId: String) {
        if (documentId in flags.value.retryingIds) return
        flags.update { it.copy(retryingIds = it.retryingIds + documentId) }
        viewModelScope.launch {
            val result = retryProcessing(documentId)
            flags.update { it.copy(retryingIds = it.retryingIds - documentId) }
            result.onFailure { error -> _events.send(LibraryEvent.ShowMessage(error.toUiText())) }
        }
    }

    private fun refresh(isUserInitiated: Boolean) {
        if (flags.value.isRefreshing) return
        // Only a pull shows the refresh indicator; the first load shows skeletons instead.
        flags.update { it.copy(isRefreshing = isUserInitiated) }
        // Silent: the cached collections still show when this fails; the documents' error is reported below.
        viewModelScope.launch { refreshCollections() }
        viewModelScope.launch {
            val result = refreshDocuments()
            // Flags first: send() waits for a collector, and the screen must not stay "loading" meanwhile.
            flags.update { it.copy(isRefreshing = false, hasRefreshedOnce = true) }
            result.onFailure { error -> _events.send(LibraryEvent.ShowMessage(error.toUiText())) }
        }
    }

    private fun import(uri: String) {
        if (flags.value.isImporting) return
        flags.update { it.copy(isImporting = true, isAddSheetOpen = false) }
        viewModelScope.launch {
            val result = uploadPdf(uri)
            flags.update { it.copy(isImporting = false) }
            result.onFailure { error -> _events.send(LibraryEvent.ShowMessage(error.toUiText())) }
        }
    }

    private fun Document.toUi(isRetrying: Boolean) = DocumentUi(
        id = id,
        title = title,
        pageCount = pageCount,
        addedAt = getRelativeTime(createdAtMillis),
        status = status,
        progress = if (status.isInProgress) progress / 100f else null,
        statusLine = statusLine(),
        isRetrying = isRetrying,
    )

    private fun User.firstName(): String? =
        name?.trim()?.split(WHITESPACE)?.firstOrNull()?.takeIf { it.isNotEmpty() }

    private fun User.avatarInitial(): String =
        (name?.trim()?.takeIf { it.isNotEmpty() } ?: email).initialGrapheme()

    private companion object {
        val WHITESPACE = Regex("\\s+")
    }
}
