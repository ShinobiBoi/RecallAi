package com.besha.recallai.feature.detail.presentation

import com.besha.recallai.core.designsystem.components.StageState
import com.besha.recallai.core.designsystem.util.UiText
import com.besha.recallai.core.model.Document
import com.besha.recallai.core.model.DocumentError
import com.besha.recallai.core.model.DocumentStatus
import com.besha.recallai.feature.detail.R
import com.besha.recallai.core.designsystem.R as DesignSystemR

/**
 * The Detail body for a document. M3 shows two stages (extracting, embedding); M4 adds summarizing.
 * The ring shows the current stage's progress, as in DetailProcessing.html.
 */
internal fun Document.toDetailContent(): DetailContent = when (status) {
    DocumentStatus.UPLOADING -> DetailContent.Processing(
        status = status,
        percent = progress,
        stages = listOf(extractStage(StageState.Waiting), embedStage(StageState.Waiting)),
    )
    DocumentStatus.EXTRACTING -> DetailContent.Processing(
        status = status,
        percent = progress,
        stages = listOf(extractStage(StageState.Active), embedStage(StageState.Waiting)),
    )
    DocumentStatus.EMBEDDING -> DetailContent.Processing(
        status = status,
        percent = progress,
        stages = listOf(extractStage(StageState.Done), embedStage(StageState.Active)),
    )
    DocumentStatus.SUMMARIZING -> DetailContent.Processing(
        status = status,
        percent = progress,
        stages = listOf(extractStage(StageState.Done), embedStage(StageState.Done)),
    )
    DocumentStatus.READY -> DetailContent.Ready(
        stages = listOf(extractStage(StageState.Done), embedStage(StageState.Done)),
    )
    DocumentStatus.FAILED -> {
        val reason = error ?: DocumentError.UNKNOWN
        DetailContent.Failed(error = reason, stages = failedStages(reason))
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
    }
}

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
