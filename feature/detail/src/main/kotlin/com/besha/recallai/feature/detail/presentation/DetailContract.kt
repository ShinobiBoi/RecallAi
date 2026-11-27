package com.besha.recallai.feature.detail.presentation

import com.besha.recallai.core.designsystem.components.StageState
import com.besha.recallai.core.designsystem.util.UiText
import com.besha.recallai.core.model.DocumentError
import com.besha.recallai.core.model.DocumentStatus

internal data class DetailState(
    val title: String = "",
    val content: DetailContent = DetailContent.Loading,
    /** A Retry is being sent. */
    val isRetrying: Boolean = false,
)

/** What the body shows. M4 adds the Summary / Details tabs for [Ready]. */
internal sealed interface DetailContent {
    data object Loading : DetailContent

    /** DetailProcessing.html: ring with [percent] of the current stage, then the stage list. */
    data class Processing(
        val status: DocumentStatus,
        val percent: Int,
        val stages: List<StageUi>,
    ) : DetailContent

    /** DetailFailed.html: reason, where it stopped, the error code and Retry. */
    data class Failed(
        val error: DocumentError,
        val stages: List<StageUi>,
    ) : DetailContent

    data class Ready(val stages: List<StageUi>) : DetailContent
}

/** One row of the pipeline (rendered by `StageRow`). [progress] is 0f–1f, shown only while active. */
internal data class StageUi(
    val number: Int,
    val title: UiText,
    val state: StageState,
    val detail: UiText? = null,
    val trailing: UiText? = null,
    val progress: Float? = null,
)

internal sealed interface DetailAction {
    data object OnRetryClick : DetailAction
}

internal sealed interface DetailEvent {
    /** The document no longer exists (deleted, or signed out): leave the screen. */
    data object DocumentGone : DetailEvent
    data class ShowMessage(val message: UiText) : DetailEvent
}
