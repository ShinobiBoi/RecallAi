package com.besha.recallai.feature.library.presentation

import com.besha.recallai.core.designsystem.util.UiText
import com.besha.recallai.core.model.DocumentStatus
import com.besha.recallai.core.model.RelativeTime
import com.besha.recallai.feature.library.domain.TimeOfDay

internal data class LibraryState(
    val timeOfDay: TimeOfDay = TimeOfDay.MORNING,
    /** First name for the greeting; null shows the greeting without a name. */
    val firstName: String? = null,
    val avatarInitial: String = "",
    /** Uploading or processing, newest first (the "Processing" section). */
    val processing: List<DocumentUi> = emptyList(),
    /** Failed documents (the "Needs attention" section). */
    val needsAttention: List<DocumentUi> = emptyList(),
    /** Ready documents (the "Recent" section). */
    val recent: List<DocumentUi> = emptyList(),
    /** First load: nothing cached yet and the first refresh hasn't finished. Shows skeletons. */
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isAddSheetOpen: Boolean = false,
    /** A picked PDF is being copied and checked. */
    val isImporting: Boolean = false,
    /** The user's collections, most recently updated first (M7). */
    val collections: List<CollectionCardUi> = emptyList(),
) {
    val isEmpty: Boolean get() = !isLoading && processing.isEmpty() && needsAttention.isEmpty() && recent.isEmpty()
}

internal data class DocumentUi(
    val id: String,
    val title: String,
    val pageCount: Int?,
    val addedAt: RelativeTime,
    val status: DocumentStatus,
    /** 0f–1f while the document is uploading or processing; null when it is Ready or Failed. */
    val progress: Float?,
    /** Stage line ("Extracting text · page 9 of 41") or failure reason; null for Ready (shows pages · time). */
    val statusLine: UiText? = null,
    /** A Retry for this document is being sent. */
    val isRetrying: Boolean = false,
)

/** A card of the Library's Collections row (M7). */
internal data class CollectionCardUi(
    val id: String,
    val name: String,
    val documentCount: Int,
)

internal sealed interface LibraryAction {
    data object OnRefresh : LibraryAction
    data object OnAddClick : LibraryAction
    data object OnAddSheetDismiss : LibraryAction
    data class OnPdfPicked(val uri: String) : LibraryAction
    data class OnRetryClick(val documentId: String) : LibraryAction
}

internal sealed interface LibraryEvent {
    data class ShowMessage(val message: UiText) : LibraryEvent
}
