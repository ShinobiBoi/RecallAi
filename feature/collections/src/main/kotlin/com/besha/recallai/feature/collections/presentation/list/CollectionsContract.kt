package com.besha.recallai.feature.collections.presentation.list

import androidx.compose.runtime.Immutable
import com.besha.recallai.core.designsystem.util.UiText
import com.besha.recallai.core.model.RelativeTime
import com.besha.recallai.feature.collections.presentation.NameDialogUi

/** The Collections screen (M7, design `Collections` without the Tags parts). */
@Immutable
internal data class CollectionsState(
    val collections: List<CollectionRowUi> = emptyList(),
    /** Nothing cached yet and the first refresh hasn't finished. */
    val isLoading: Boolean = true,
    val nameDialog: NameDialogUi? = null,
    /** The collection waiting for delete confirmation. */
    val deleteTarget: CollectionRowUi? = null,
) {
    val isEmpty: Boolean get() = !isLoading && collections.isEmpty()
}

@Immutable
internal data class CollectionRowUi(
    val id: String,
    val name: String,
    val documentCount: Int,
    val updatedAt: RelativeTime,
)

internal sealed interface CollectionsAction {
    data object OnNewClick : CollectionsAction
    data class OnRenameClick(val collectionId: String) : CollectionsAction
    data class OnDeleteClick(val collectionId: String) : CollectionsAction
    data object OnDeleteConfirm : CollectionsAction
    data object OnDeleteDismiss : CollectionsAction
    data class OnNameChange(val name: String) : CollectionsAction
    data object OnNameConfirm : CollectionsAction
    data object OnNameDismiss : CollectionsAction
}

internal sealed interface CollectionsEvent {
    data class ShowMessage(val message: UiText) : CollectionsEvent

    /** A new collection was created: open it so documents can be added. */
    data class OpenCollection(val collectionId: String) : CollectionsEvent
}
