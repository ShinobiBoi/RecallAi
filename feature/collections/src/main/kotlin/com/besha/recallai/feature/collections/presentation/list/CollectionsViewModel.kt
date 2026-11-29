package com.besha.recallai.feature.collections.presentation.list

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.besha.recallai.core.designsystem.util.toUiText
import com.besha.recallai.core.domain.usecase.CreateCollectionUseCase
import com.besha.recallai.core.domain.usecase.GetRelativeTimeUseCase
import com.besha.recallai.core.domain.usecase.ObserveCollectionsUseCase
import com.besha.recallai.core.domain.usecase.RefreshCollectionsUseCase
import com.besha.recallai.core.domain.util.CollectionError
import com.besha.recallai.core.domain.util.Result
import com.besha.recallai.core.domain.util.onFailure
import com.besha.recallai.core.model.Collection
import com.besha.recallai.feature.collections.domain.usecase.DeleteCollectionUseCase
import com.besha.recallai.feature.collections.domain.usecase.RenameCollectionUseCase
import com.besha.recallai.feature.collections.presentation.ARG_CREATE_NEW
import com.besha.recallai.feature.collections.presentation.NameDialogUi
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
 * The user's collections (M7): create, rename and delete. The name being typed survives process death; a
 * name error clears as soon as the name changes.
 */
@HiltViewModel
internal class CollectionsViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    observeCollections: ObserveCollectionsUseCase,
    private val refreshCollections: RefreshCollectionsUseCase,
    private val createCollection: CreateCollectionUseCase,
    private val renameCollection: RenameCollectionUseCase,
    private val deleteCollection: DeleteCollectionUseCase,
    private val getRelativeTime: GetRelativeTimeUseCase,
) : ViewModel() {

    private data class Ui(
        val hasRefreshedOnce: Boolean = false,
        val nameDialog: NameDialogUi? = null,
        val deleteTargetId: String? = null,
    )

    private val ui = MutableStateFlow(Ui(nameDialog = restoredDialog()))

    private val _events = Channel<CollectionsEvent>()
    val events = _events.receiveAsFlow()

    /** null until the cache has emitted once. */
    private val collections = observeCollections()
        .map<List<Collection>, List<Collection>?> { it }
        .onStart { emit(null) }

    val state: StateFlow<CollectionsState> = combine(collections, ui) { collections, ui ->
        val rows = collections.orEmpty().map { it.toRow() }
        CollectionsState(
            collections = rows,
            isLoading = collections == null || (collections.isEmpty() && !ui.hasRefreshedOnce),
            nameDialog = ui.nameDialog,
            deleteTarget = rows.firstOrNull { it.id == ui.deleteTargetId },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CollectionsState(nameDialog = ui.value.nameDialog))

    init {
        viewModelScope.launch {
            val result = refreshCollections()
            ui.update { it.copy(hasRefreshedOnce = true) }
            result.onFailure { error -> _events.send(CollectionsEvent.ShowMessage(error.toUiText())) }
        }
        // "New collection" from the Library opens the dialog once (not again after process death).
        if (savedStateHandle.get<Boolean>(ARG_CREATE_NEW) == true && savedStateHandle.get<Boolean>(KEY_CREATE_HANDLED) != true) {
            savedStateHandle[KEY_CREATE_HANDLED] = true
            openDialog(renamingId = null, name = "")
        }
    }

    fun onAction(action: CollectionsAction) {
        when (action) {
            CollectionsAction.OnNewClick -> openDialog(renamingId = null, name = "")
            is CollectionsAction.OnRenameClick -> {
                val current = state.value.collections.firstOrNull { it.id == action.collectionId } ?: return
                openDialog(renamingId = current.id, name = current.name)
            }
            is CollectionsAction.OnNameChange -> {
                savedStateHandle[KEY_DIALOG_NAME] = action.name
                ui.update { it.copy(nameDialog = it.nameDialog?.copy(name = action.name, error = null)) }
            }
            CollectionsAction.OnNameConfirm -> saveName()
            CollectionsAction.OnNameDismiss -> closeDialog()
            is CollectionsAction.OnDeleteClick -> ui.update { it.copy(deleteTargetId = action.collectionId) }
            CollectionsAction.OnDeleteDismiss -> ui.update { it.copy(deleteTargetId = null) }
            CollectionsAction.OnDeleteConfirm -> delete()
        }
    }

    private fun openDialog(renamingId: String?, name: String) {
        savedStateHandle[KEY_DIALOG_OPEN] = true
        savedStateHandle[KEY_DIALOG_RENAMING] = renamingId
        savedStateHandle[KEY_DIALOG_NAME] = name
        ui.update { it.copy(nameDialog = NameDialogUi(renamingId = renamingId, name = name)) }
    }

    private fun closeDialog() {
        savedStateHandle[KEY_DIALOG_OPEN] = false
        ui.update { it.copy(nameDialog = null) }
    }

    private fun restoredDialog(): NameDialogUi? =
        if (savedStateHandle.get<Boolean>(KEY_DIALOG_OPEN) == true) {
            NameDialogUi(
                renamingId = savedStateHandle.get<String>(KEY_DIALOG_RENAMING),
                name = savedStateHandle.get<String>(KEY_DIALOG_NAME).orEmpty(),
            )
        } else {
            null
        }

    private fun saveName() {
        val dialog = ui.value.nameDialog ?: return
        if (dialog.isSaving) return
        ui.update { it.copy(nameDialog = dialog.copy(isSaving = true, error = null)) }
        viewModelScope.launch {
            val renamingId = dialog.renamingId
            if (renamingId == null) {
                when (val result = createCollection(dialog.name)) {
                    is Result.Success -> {
                        closeDialog()
                        _events.send(CollectionsEvent.OpenCollection(result.data.id))
                    }
                    is Result.Error -> showError(result.error)
                }
            } else {
                when (val result = renameCollection(renamingId, dialog.name)) {
                    is Result.Success -> closeDialog()
                    is Result.Error -> showError(result.error)
                }
            }
        }
    }

    /** Name problems stay in the dialog; network problems also keep it open so the name isn't lost. */
    private suspend fun showError(error: CollectionError) {
        ui.update { it.copy(nameDialog = it.nameDialog?.copy(isSaving = false, error = (error as? CollectionError.Name)?.error?.toUiText())) }
        if (error is CollectionError.Data) _events.send(CollectionsEvent.ShowMessage(error.toUiText()))
    }

    private fun delete() {
        val id = ui.value.deleteTargetId ?: return
        ui.update { it.copy(deleteTargetId = null) }
        viewModelScope.launch {
            deleteCollection(id).onFailure { error -> _events.send(CollectionsEvent.ShowMessage(error.toUiText())) }
        }
    }

    private fun Collection.toRow() = CollectionRowUi(
        id = id,
        name = name,
        documentCount = documentCount,
        updatedAt = getRelativeTime(updatedAtMillis),
    )

    private companion object {
        const val KEY_DIALOG_OPEN = "collections_dialog_open"
        const val KEY_DIALOG_RENAMING = "collections_dialog_renaming"
        const val KEY_DIALOG_NAME = "collections_dialog_name"
        const val KEY_CREATE_HANDLED = "collections_create_handled"
    }
}
