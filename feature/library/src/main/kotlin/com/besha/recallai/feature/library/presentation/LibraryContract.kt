package com.besha.recallai.feature.library.presentation

import com.besha.recallai.core.designsystem.util.UiText
import com.besha.recallai.core.model.DocumentStatus
import com.besha.recallai.feature.library.domain.RelativeTime
import com.besha.recallai.feature.library.domain.TimeOfDay

internal data class LibraryState(
    val timeOfDay: TimeOfDay = TimeOfDay.MORNING,
    /** First name for the greeting; null shows the greeting without a name. */
    val firstName: String? = null,
    val avatarInitial: String = "",
    val documents: List<DocumentUi> = emptyList(),
    /** First load: nothing cached yet and the first refresh hasn't finished. Shows skeletons. */
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isAddSheetOpen: Boolean = false,
    /** A picked PDF is being copied and checked. */
    val isImporting: Boolean = false,
) {
    val isEmpty: Boolean get() = !isLoading && documents.isEmpty()
}

internal data class DocumentUi(
    val id: String,
    val title: String,
    val pageCount: Int?,
    val addedAt: RelativeTime,
    val status: DocumentStatus,
    /** 0f–1f while the document is uploading or processing; null when it is Ready or Failed. */
    val progress: Float?,
)

internal sealed interface LibraryAction {
    data object OnRefresh : LibraryAction
    data object OnAddClick : LibraryAction
    data object OnAddSheetDismiss : LibraryAction
    data class OnPdfPicked(val uri: String) : LibraryAction
}

internal sealed interface LibraryEvent {
    data class ShowMessage(val message: UiText) : LibraryEvent
}
