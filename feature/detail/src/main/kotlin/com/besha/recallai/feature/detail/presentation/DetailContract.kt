package com.besha.recallai.feature.detail.presentation

import androidx.compose.runtime.Immutable
import com.besha.recallai.core.designsystem.components.StageState
import com.besha.recallai.core.designsystem.util.UiText
import com.besha.recallai.core.model.DocumentError
import com.besha.recallai.core.model.DocumentStatus
import com.besha.recallai.core.model.KeyPoint
import com.besha.recallai.core.model.MarkedSegment
import com.besha.recallai.core.model.QuestionSuggestion
import com.besha.recallai.core.model.RelativeTime
import java.time.LocalDate

internal data class DetailState(
    val title: String = "",
    val content: DetailContent = DetailContent.Loading,
    /** A Retry is being sent. */
    val isRetrying: Boolean = false,
    /** The Ready tabs (M4). Survives process death through SavedStateHandle. */
    val selectedTab: DetailTab = DetailTab.SUMMARY,
    /** "Generate summary" / "Try again" is being sent. */
    val isRequestingSummary: Boolean = false,
    val isDeleteDialogVisible: Boolean = false,
    val isDeleting: Boolean = false,
    /** The Ask tab (M6): what is typed, suggestions from the key points, and the size of the saved thread. */
    val askInput: String = "",
    val askSuggestions: List<QuestionSuggestion> = emptyList(),
    val chatMessageCount: Int = 0,
    /** All the user's collections, by name, marking the ones this document is in (M7). */
    val collections: List<DocumentCollectionUi> = emptyList(),
    val isCollectionsSheetVisible: Boolean = false,
    /** Ticked collections in the open sheet. */
    val collectionsSelection: Set<String> = emptySet(),
    val isSavingCollections: Boolean = false,
    /** "New collection" from the sheet. */
    val newCollectionDialog: NewCollectionDialogUi? = null,
) {
    val memberCollections: List<DocumentCollectionUi> get() = collections.filter { it.isMember }
}

@Immutable
internal data class DocumentCollectionUi(
    val id: String,
    val name: String,
    val isMember: Boolean,
)

@Immutable
internal data class NewCollectionDialogUi(
    val name: String,
    val error: UiText? = null,
    val isSaving: Boolean = false,
)

/** Summary / Ask / Details (README: Flashcards and Quizzes are out of scope). */
internal enum class DetailTab { SUMMARY, ASK, DETAILS }

/** What the body shows. */
internal sealed interface DetailContent {
    data object Loading : DetailContent

    /** DetailProcessing.html: ring with [percent] of the current stage, then the stage list. */
    data class Processing(
        val status: DocumentStatus,
        val percent: Int,
        val stages: List<StageUi>,
    ) : DetailContent

    /** DetailFailed.html: reason, where it stopped, the error code, Retry and Remove. */
    data class Failed(
        val error: DocumentError,
        val stages: List<StageUi>,
    ) : DetailContent

    /**
     * DetailSummary.html / DetailInfo.html. Also used while the summary is being written ([status] is
     * `SUMMARIZING`): the document is already indexed, so the tabs show and the Summary tab waits.
     */
    data class Ready(
        val status: DocumentStatus,
        val info: DocumentInfoUi,
        val summary: SummaryUi,
    ) : DetailContent
}

/** The header card and the Details tab. */
internal data class DocumentInfoUi(
    val fileName: String,
    val pageCount: Int?,
    val sizeBytes: Long,
    val addedAt: RelativeTime,
    val addedOn: LocalDate,
    val passagesIndexed: Int,
)

internal sealed interface SummaryUi {
    /** The summary step is running. */
    data object Writing : SummaryUi

    /** Processed before M4: offer "Generate summary". */
    data object Missing : SummaryUi

    /** The summary step gave up: offer "Try again". */
    data object Failed : SummaryUi

    /** [segments] is the text split at `[n]` markers, which point at `keyPoints[n - 1]`. */
    data class Ready(
        val segments: List<MarkedSegment>,
        val keyPoints: List<KeyPoint>,
    ) : SummaryUi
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
    data class OnTabSelect(val tab: DetailTab) : DetailAction

    /** "Generate summary" (none yet) and "Try again" (failed) on the Summary tab. */
    data object OnGenerateSummaryClick : DetailAction
    data object OnDeleteClick : DetailAction
    data object OnDeleteConfirm : DetailAction
    data object OnDeleteDismiss : DetailAction
    data class OnAskInputChange(val text: String) : DetailAction

    /** The typed question was handed to the document chat: clear the field. */
    data object OnAskSent : DetailAction

    data object OnCollectionsClick : DetailAction
    data class OnCollectionToggle(val collectionId: String) : DetailAction
    data object OnCollectionsConfirm : DetailAction
    data object OnCollectionsDismiss : DetailAction
    data object OnNewCollectionClick : DetailAction
    data class OnNewCollectionNameChange(val name: String) : DetailAction
    data object OnNewCollectionConfirm : DetailAction
    data object OnNewCollectionDismiss : DetailAction
}

internal sealed interface DetailEvent {
    /** The document no longer exists (deleted, or signed out): leave the screen. */
    data object DocumentGone : DetailEvent
    data class ShowMessage(val message: UiText) : DetailEvent
}
