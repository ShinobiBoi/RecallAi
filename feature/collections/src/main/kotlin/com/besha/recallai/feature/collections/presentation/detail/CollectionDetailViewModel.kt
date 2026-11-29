package com.besha.recallai.feature.collections.presentation.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.besha.recallai.core.designsystem.util.toUiText
import com.besha.recallai.core.domain.util.CollectionError
import com.besha.recallai.core.domain.util.Result
import com.besha.recallai.core.domain.util.onFailure
import com.besha.recallai.core.domain.util.onSuccess
import com.besha.recallai.core.model.Collection
import com.besha.recallai.core.model.Document
import com.besha.recallai.core.model.DocumentStatus
import com.besha.recallai.feature.collections.domain.usecase.AddDocumentsToCollectionUseCase
import com.besha.recallai.feature.collections.domain.usecase.DeleteCollectionUseCase
import com.besha.recallai.feature.collections.domain.usecase.ObserveCollectionUseCase
import com.besha.recallai.feature.collections.domain.usecase.ObserveDocumentsUseCase
import com.besha.recallai.feature.collections.domain.usecase.RemoveDocumentFromCollectionUseCase
import com.besha.recallai.feature.collections.domain.usecase.RenameCollectionUseCase
import com.besha.recallai.feature.collections.presentation.ARG_COLLECTION_ID
import com.besha.recallai.feature.collections.presentation.NameDialogUi
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * One collection (M7). Its documents come from the cached collection joined with the cached library, so a
 * deleted document drops out at once. When the collection itself disappears the screen closes.
 */
@HiltViewModel
internal class CollectionDetailViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    observeCollection: ObserveCollectionUseCase,
    observeDocuments: ObserveDocumentsUseCase,
    private val addDocuments: AddDocumentsToCollectionUseCase,
    private val removeDocument: RemoveDocumentFromCollectionUseCase,
    private val renameCollection: RenameCollectionUseCase,
    private val deleteCollection: DeleteCollectionUseCase,
) : ViewModel() {

    private val collectionId: String = checkNotNull(savedStateHandle[ARG_COLLECTION_ID])

    private data class Ui(
        val isPickerVisible: Boolean = false,
        val pickerSelection: Set<String> = emptySet(),
        val isAdding: Boolean = false,
        val removingIds: Set<String> = emptySet(),
        val nameDialog: NameDialogUi? = null,
        val isDeleteDialogVisible: Boolean = false,
    )

    private val ui = MutableStateFlow(
        Ui(
            nameDialog = savedStateHandle.get<String>(KEY_DIALOG_NAME)?.let { NameDialogUi(collectionId, it) },
        ),
    )

    private val _events = Channel<CollectionDetailEvent>()
    val events = _events.receiveAsFlow()

    /** Set once the collection has been seen, so a later null means "deleted" rather than "not loaded". */
    private var hasSeenCollection = false

    private val collection = observeCollection(collectionId)
        .onEach { collection ->
            if (collection != null) {
                hasSeenCollection = true
            } else if (hasSeenCollection) {
                _events.send(CollectionDetailEvent.Close)
            }
        }
        .map<Collection?, Collection?> { it }

    private val documents = observeDocuments()
        .map<List<Document>, List<Document>?> { it }
        .onStart { emit(null) }

    val state: StateFlow<CollectionDetailState> = combine(collection, documents, ui) { collection, documents, ui ->
        val library = documents.orEmpty()
        val byId = library.associateBy { it.id }
        val members = collection?.documentIds.orEmpty().mapNotNull { byId[it] }
        val memberIds = members.mapTo(HashSet()) { it.id }
        CollectionDetailState(
            name = collection?.name.orEmpty(),
            documents = members.map { it.toUi() },
            readyCount = members.count { it.status == DocumentStatus.READY },
            isLoading = collection == null || documents == null,
            pickable = library.filter { it.id !in memberIds && it.status != DocumentStatus.FAILED }.map { it.toUi() },
            isPickerVisible = ui.isPickerVisible,
            pickerSelection = ui.pickerSelection,
            isAdding = ui.isAdding,
            removingIds = ui.removingIds,
            nameDialog = ui.nameDialog,
            isDeleteDialogVisible = ui.isDeleteDialogVisible,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CollectionDetailState(nameDialog = ui.value.nameDialog))

    fun onAction(action: CollectionDetailAction) {
        when (action) {
            CollectionDetailAction.OnAddDocumentsClick ->
                ui.update { it.copy(isPickerVisible = true, pickerSelection = emptySet()) }
            is CollectionDetailAction.OnPickerToggle -> ui.update {
                val selection = it.pickerSelection
                it.copy(
                    pickerSelection = if (action.documentId in selection) {
                        selection - action.documentId
                    } else {
                        selection + action.documentId
                    },
                )
            }
            CollectionDetailAction.OnPickerDismiss -> ui.update { it.copy(isPickerVisible = false, pickerSelection = emptySet()) }
            CollectionDetailAction.OnPickerConfirm -> add()
            is CollectionDetailAction.OnRemoveDocument -> remove(action.documentId)
            CollectionDetailAction.OnRenameClick -> {
                val name = state.value.name
                savedStateHandle[KEY_DIALOG_NAME] = name
                ui.update { it.copy(nameDialog = NameDialogUi(collectionId, name)) }
            }
            is CollectionDetailAction.OnNameChange -> {
                savedStateHandle[KEY_DIALOG_NAME] = action.name
                ui.update { it.copy(nameDialog = it.nameDialog?.copy(name = action.name, error = null)) }
            }
            CollectionDetailAction.OnNameConfirm -> rename()
            CollectionDetailAction.OnNameDismiss -> closeNameDialog()
            CollectionDetailAction.OnDeleteClick -> ui.update { it.copy(isDeleteDialogVisible = true) }
            CollectionDetailAction.OnDeleteDismiss -> ui.update { it.copy(isDeleteDialogVisible = false) }
            CollectionDetailAction.OnDeleteConfirm -> delete()
        }
    }

    private fun add() {
        val selection = ui.value.pickerSelection
        if (ui.value.isAdding) return
        if (selection.isEmpty()) {
            ui.update { it.copy(isPickerVisible = false) }
            return
        }
        ui.update { it.copy(isAdding = true) }
        viewModelScope.launch {
            val result = addDocuments(collectionId, selection)
            ui.update {
                if (result is Result.Success) {
                    it.copy(isAdding = false, isPickerVisible = false, pickerSelection = emptySet())
                } else {
                    it.copy(isAdding = false) // the sheet stays open with the selection, to try again
                }
            }
            result.onFailure { error -> _events.send(CollectionDetailEvent.ShowMessage(error.toUiText())) }
        }
    }

    private fun remove(documentId: String) {
        if (documentId in ui.value.removingIds) return
        ui.update { it.copy(removingIds = it.removingIds + documentId) }
        viewModelScope.launch {
            val result = removeDocument(collectionId, documentId)
            ui.update { it.copy(removingIds = it.removingIds - documentId) }
            result.onFailure { error -> _events.send(CollectionDetailEvent.ShowMessage(error.toUiText())) }
        }
    }

    private fun rename() {
        val dialog = ui.value.nameDialog ?: return
        if (dialog.isSaving) return
        ui.update { it.copy(nameDialog = dialog.copy(isSaving = true, error = null)) }
        viewModelScope.launch {
            renameCollection(collectionId, dialog.name)
                .onSuccess { closeNameDialog() }
                .onFailure { error ->
                    ui.update {
                        it.copy(nameDialog = it.nameDialog?.copy(isSaving = false, error = (error as? CollectionError.Name)?.error?.toUiText()))
                    }
                    if (error is CollectionError.Data) _events.send(CollectionDetailEvent.ShowMessage(error.toUiText()))
                }
        }
    }

    private fun closeNameDialog() {
        savedStateHandle[KEY_DIALOG_NAME] = null
        ui.update { it.copy(nameDialog = null) }
    }

    private fun delete() {
        ui.update { it.copy(isDeleteDialogVisible = false) }
        viewModelScope.launch {
            // On success the collection flow emits null and the screen closes.
            deleteCollection(collectionId).onFailure { error ->
                _events.send(CollectionDetailEvent.ShowMessage(error.toUiText()))
            }
        }
    }

    private fun Document.toUi() = CollectionDocumentUi(id = id, title = title, pageCount = pageCount, status = status)

    private companion object {
        const val KEY_DIALOG_NAME = "collection_detail_dialog_name"
    }
}
