package com.besha.recallai.feature.detail.presentation

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isNull
import com.besha.recallai.core.designsystem.components.StageState
import com.besha.recallai.core.designsystem.util.UiText
import com.besha.recallai.core.model.Document
import com.besha.recallai.core.model.DocumentError
import com.besha.recallai.core.model.DocumentStatus
import com.besha.recallai.core.model.DocumentSummary
import com.besha.recallai.core.model.KeyPoint
import com.besha.recallai.core.model.RelativeTime
import com.besha.recallai.core.model.SummarySegment
import com.besha.recallai.feature.detail.R
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import java.time.LocalDate

/*
 * Break vectors: every status, every failure reason (which stage it stopped in), UNKNOWN with and
 * without processed pages, a failed document with no code, an unknown page count, progress only on the
 * active stage, and the four summary states (writing beats a stale failure; a summary beats the flag).
 */
class DetailContentMapperTest {

    private val addedOn = LocalDate.of(2026, 11, 20)

    private fun document(
        status: DocumentStatus,
        progress: Int = 0,
        error: DocumentError? = null,
        processedPages: Int = 0,
        pageCount: Int? = 48,
        summary: DocumentSummary? = null,
        summaryFailed: Boolean = false,
    ) = Document(
        id = "1",
        title = "T",
        fileName = "t.pdf",
        sizeBytes = 1,
        pageCount = pageCount,
        status = status,
        progress = progress,
        createdAtMillis = 0,
        error = error,
        processedPages = processedPages,
        summary = summary,
        summaryFailed = summaryFailed,
        chunkCount = 27,
    )

    private fun Document.content() = toDetailContent(addedAt = RelativeTime.Yesterday, addedOn = addedOn)

    private fun DetailContent.stageStates(): List<StageState> = when (this) {
        is DetailContent.Processing -> stages
        is DetailContent.Failed -> stages
        is DetailContent.Ready, DetailContent.Loading -> emptyList()
    }.map { it.state }

    private fun Document.summaryUi() = (content() as DetailContent.Ready).summary

    @Test
    fun `extracting is active with the page being read and a bar`() {
        val content = document(DocumentStatus.EXTRACTING, progress = 50).content() as DetailContent.Processing
        assertThat(content.percent).isEqualTo(50)
        assertThat(content.stageStates()).containsExactly(StageState.Active, StageState.Waiting, StageState.Waiting)
        val extract = content.stages[0]
        assertThat(extract.detail).isEqualTo(UiText.StringResource(R.string.stage_extract_page, arrayOf(25, 48)))
        assertThat(extract.progress).isEqualTo(0.5f)
        assertThat(content.stages[1].progress).isNull()
    }

    @Test
    fun `embedding shows indexed pages and extraction as done`() {
        val content = document(DocumentStatus.EMBEDDING, progress = 62, processedPages = 30)
            .content() as DetailContent.Processing
        assertThat(content.stageStates()).containsExactly(StageState.Done, StageState.Active, StageState.Waiting)
        assertThat(content.stages[0].detail)
            .isEqualTo(UiText.StringResource(R.string.stage_extract_pages_done, arrayOf(48, 48)))
        assertThat(content.stages[1].detail)
            .isEqualTo(UiText.StringResource(R.string.stage_embed_pages, arrayOf(30, 48)))
    }

    @Test
    fun `unknown page count falls back to percentages`() {
        val content = document(DocumentStatus.EMBEDDING, progress = 10, pageCount = null)
            .content() as DetailContent.Processing
        assertThat(content.stages[0].detail).isNull()
        assertThat(content.stages[1].detail).isEqualTo(UiText.StringResource(R.string.stage_embed_percent, arrayOf(10)))
    }

    @Test
    fun `uploading waits on every stage`() {
        assertThat(document(DocumentStatus.UPLOADING, progress = 30).content().stageStates())
            .containsExactly(StageState.Waiting, StageState.Waiting, StageState.Waiting)
    }

    @Test
    fun `ready shows the file info for the tabs`() {
        val content = document(DocumentStatus.READY).content() as DetailContent.Ready
        assertThat(content.status).isEqualTo(DocumentStatus.READY)
        assertThat(content.info).isEqualTo(
            DocumentInfoUi(
                fileName = "t.pdf",
                pageCount = 48,
                sizeBytes = 1,
                addedAt = RelativeTime.Yesterday,
                addedOn = addedOn,
                passagesIndexed = 27,
            ),
        )
    }

    @Test
    fun `summarizing shows the tabs with the summary being written, even after an earlier failure`() {
        val content = document(DocumentStatus.SUMMARIZING, summaryFailed = true).content()
        assertThat(content).isInstanceOf<DetailContent.Ready>()
        assertThat((content as DetailContent.Ready).summary).isEqualTo(SummaryUi.Writing)
    }

    @Test
    fun `ready without a summary offers to generate one, or to try again after a failure`() {
        assertThat(document(DocumentStatus.READY).summaryUi()).isEqualTo(SummaryUi.Missing)
        assertThat(document(DocumentStatus.READY, summaryFailed = true).summaryUi()).isEqualTo(SummaryUi.Failed)
    }

    @Test
    fun `a ready summary is split at its markers`() {
        val summary = DocumentSummary("Spacing helps [1].", listOf(KeyPoint("Spacing", 12)))
        assertThat(document(DocumentStatus.READY, summary = summary).summaryUi()).isEqualTo(
            SummaryUi.Ready(
                segments = listOf(SummarySegment.Text("Spacing helps "), SummarySegment.Marker(1), SummarySegment.Text(".")),
                keyPoints = summary.keyPoints,
            ),
        )
    }

    @ParameterizedTest
    @EnumSource(DocumentError::class, names = ["NO_TEXT", "PDF_LOCKED", "EXTRACT_FAILED", "FILE_MISSING"])
    fun `extraction failures stop at stage 1`(error: DocumentError) {
        val content = document(DocumentStatus.FAILED, error = error).content() as DetailContent.Failed
        assertThat(content.error).isEqualTo(error)
        assertThat(content.stageStates()).containsExactly(StageState.Failed, StageState.Skipped, StageState.Skipped)
    }

    @Test
    fun `embedding failure says where it stopped`() {
        val content = document(DocumentStatus.FAILED, error = DocumentError.EMBED_FAILED, processedPages = 20)
            .content() as DetailContent.Failed
        assertThat(content.stageStates()).containsExactly(StageState.Done, StageState.Failed, StageState.Skipped)
        assertThat(content.stages[1].detail)
            .isEqualTo(UiText.StringResource(R.string.stage_stopped_after_page, arrayOf(20)))
    }

    @Test
    fun `upload failure skips every stage`() {
        assertThat(document(DocumentStatus.FAILED, error = DocumentError.UPLOAD_FAILED).content().stageStates())
            .containsExactly(StageState.Skipped, StageState.Skipped, StageState.Skipped)
    }

    @Test
    fun `unknown failure is placed by processed pages`() {
        assertThat(
            document(DocumentStatus.FAILED, error = DocumentError.UNKNOWN, processedPages = 5).content().stageStates(),
        ).containsExactly(StageState.Done, StageState.Failed, StageState.Skipped)
        assertThat(
            document(DocumentStatus.FAILED, error = DocumentError.UNKNOWN, processedPages = 0).content().stageStates(),
        ).containsExactly(StageState.Failed, StageState.Skipped, StageState.Skipped)
    }

    @Test
    fun `failed without a code is unknown`() {
        val content = document(DocumentStatus.FAILED, error = null).content() as DetailContent.Failed
        assertThat(content.error).isEqualTo(DocumentError.UNKNOWN)
    }
}
