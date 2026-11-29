package com.besha.recallai.feature.collections.presentation.detail

import androidx.compose.runtime.Immutable
import com.besha.recallai.core.designsystem.util.UiText
import com.besha.recallai.core.model.DocumentStatus
import com.besha.recallai.feature.collections.presentation.NameDialogUi

/** One collection (M7): its documents, Add documents, Ask and Search on it, rename and delete. */
@Immutable
internal data class CollectionDetailState(
    val name: String = "",
    /** Documents in the collection, newest-added first. */
    val documents: List<CollectionDocumentUi> = emptyList(),
    /** Ready documents in the collection; Ask needs at least one (M7 decision 7). */
    val readyCount: Int = 0,
    val isLoading: Boolean = true,
    /** Library documents not in the collection yet, for the Add documents sheet. */
    val pickable: List<CollectionDocumentUi> = emptyList(),
    val isPickerVisible: Boolean = false,
    val pickerSelection: Set<String> = emptySet(),
    val isAdding: Boolean = false,
    /** Documents being removed right now (their remove button is disabled). */
    val removingIds: Set<String> = emptySet(),
    val nameDialog: NameDialogUi? = null,
    val isDeleteDialogVisible: Boolean = false,
) {
    val canAsk: Boolean get() = readyCount > 0
    val canSearch: Boolean get() = documents.isNotEmpty()
}

@Immutable
internal data class CollectionDocumentUi(
    val id: String,
    val title: String,
    val pageCount: Int?,
    val status: DocumentStatus,
)

internal sealed interface CollectionDetailAction {
    data object OnAddDocumentsClick : CollectionDetailAction
    data class OnPickerToggle(val documentId: String) : CollectionDetailAction
    data object OnPickerConfirm : CollectionDetailAction
    data object OnPickerDismiss : CollectionDetailAction
    data class OnRemoveDocument(val documentId: String) : CollectionDetailAction
    data object OnRenameClick : CollectionDetailAction
    data class OnNameChange(val name: String) : CollectionDetailAction
    data object OnNameConfirm : CollectionDetailAction
    data object OnNameDismiss : CollectionDetailAction
    data object OnDeleteClick : CollectionDetailAction
    data object OnDeleteConfirm : CollectionDetailAction
    data object OnDeleteDismiss : CollectionDetailAction
}

internal sealed interface CollectionDetailEvent {
    data class ShowMessage(val message: UiText) : CollectionDetailEvent

    /** The collection was deleted (here or on another device): leave the screen. */
    data object Close : CollectionDetailEvent
}
