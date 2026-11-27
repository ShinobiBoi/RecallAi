package com.besha.recallai.feature.detail.presentation

import com.besha.recallai.core.designsystem.components.StageState
import com.besha.recallai.core.designsystem.util.UiText
import com.besha.recallai.core.model.Document
import com.besha.recallai.core.model.DocumentError
import com.besha.recallai.core.model.DocumentStatus
import com.besha.recallai.core.model.RelativeTime
import com.besha.recallai.core.model.summarySegments
import com.besha.recallai.feature.detail.R
import java.time.LocalDate
import com.besha.recallai.core.designsystem.R as DesignSystemR

/**
 * The Detail body for a document: three stages while processing (DetailProcessing.html), the tabs once
 * the document is indexed. The ring shows the current stage's progress.
 */
internal fun Document.toDetailContent(addedAt: RelativeTime, addedOn: LocalDate): DetailContent = when (status) {
    DocumentStatus.UPLOADING -> processing(StageState.Waiting, StageState.Waiting)
    DocumentStatus.EXTRACTING -> processing(StageState.Active, StageState.Waiting)
    DocumentStatus.EMBEDDING -> processing(StageState.Done, StageState.Active)
    // Indexed already: show the tabs while the summary is written.
    DocumentStatus.SUMMARIZING, DocumentStatus.READY -> DetailContent.Ready(
        status = status,
        info = DocumentInfoUi(
            fileName = fileName,
            pageCount = pageCount,
            sizeBytes = sizeBytes,
            addedAt = addedAt,
            addedOn = addedOn,
            passagesIndexed = chunkCount,
        ),
        summary = toSummaryUi(),
    )
    DocumentStatus.FAILED -> {
        val reason = error ?: DocumentError.UNKNOWN
        DetailContent.Failed(error = reason, stages = failedStages(reason))
    }
}

private fun Document.processing(extract: StageState, embed: StageState) = DetailContent.Processing(
    status = status,
    percent = progress,
    stages = listOf(extractStage(extract), embedStage(embed), summarizeStage(StageState.Waiting)),
)

private fun Document.toSummaryUi(): SummaryUi {
    val summary = summary
    return when {
        status == DocumentStatus.SUMMARIZING -> SummaryUi.Writing
        summary != null -> SummaryUi.Ready(segments = summary.summarySegments(), keyPoints = summary.keyPoints)
        summaryFailed -> SummaryUi.Failed
        else -> SummaryUi.Missing
    }
}

/** Where the pipeline stopped for each failure reason (DetailFailed.html). */
private fun Document.failedStages(reason: DocumentError): List<StageUi> {
    val failedWhileEmbedding = when (reason) {
        DocumentError.EMBED_FAILED -> true
        DocumentError.UNKNOWN -> processedPages > 0
        else -> false
    }
    return when {
        // Upload never finished: neither stage ran.
        reason == DocumentError.UPLOAD_FAILED ->
            listOf(extractStage(StageState.Skipped), embedStage(StageState.Skipped))
        failedWhileEmbedding -> listOf(extractStage(StageState.Done), embedStage(StageState.Failed))
        else -> listOf(extractStage(StageState.Failed), embedStage(StageState.Skipped))
    } + summarizeStage(StageState.Skipped)
}

private fun summarizeStage(state: StageState) = StageUi(
    number = 3,
    title = UiText.StringResource(DesignSystemR.string.stage_summarizing),
    state = state,
    trailing = state.trailing(),
)

private fun Document.extractStage(state: StageState): StageUi {
    val pages = pageCount?.takeIf { it > 0 }
    return StageUi(
        number = 1,
        title = UiText.StringResource(DesignSystemR.string.stage_extracting),
        state = state,
        detail = when (state) {
            StageState.Done -> pages?.let { UiText.StringResource(R.string.stage_extract_pages_done, arrayOf(it, it)) }
            StageState.Active -> if (pages != null) {
                val page = (progress * pages / 100 + 1).coerceIn(1, pages)
                UiText.StringResource(R.string.stage_extract_page, arrayOf(page, pages))
            } else {
                UiText.StringResource(R.string.stage_extract_percent, arrayOf(progress))
            }
            StageState.Failed -> UiText.StringResource(R.string.stage_stopped)
            StageState.Waiting, StageState.Skipped -> null
        },
        trailing = state.trailing(),
        progress = if (state == StageState.Active) progress / 100f else null,
    )
}

private fun Document.embedStage(state: StageState): StageUi {
    val pages = pageCount?.takeIf { it > 0 }
    return StageUi(
        number = 2,
        title = UiText.StringResource(DesignSystemR.string.stage_embedding),
        state = state,
        detail = when (state) {
            StageState.Active -> if (pages != null) {
                UiText.StringResource(R.string.stage_embed_pages, arrayOf(processedPages.coerceIn(0, pages), pages))
            } else {
                UiText.StringResource(R.string.stage_embed_percent, arrayOf(progress))
            }
            StageState.Failed -> if (processedPages > 0) {
                UiText.StringResource(R.string.stage_stopped_after_page, arrayOf(processedPages))
            } else {
                UiText.StringResource(R.string.stage_stopped)
            }
            StageState.Done, StageState.Waiting, StageState.Skipped -> null
        },
        trailing = state.trailing(),
        progress = if (state == StageState.Active) progress / 100f else null,
    )
}

private fun StageState.trailing(): UiText? = when (this) {
    StageState.Done -> UiText.StringResource(R.string.stage_done)
    StageState.Active -> UiText.StringResource(R.string.stage_now)
    StageState.Waiting -> UiText.StringResource(R.string.stage_waiting)
    StageState.Skipped -> UiText.StringResource(R.string.stage_skipped)
    StageState.Failed -> null
}
