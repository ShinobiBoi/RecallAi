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
import com.besha.recallai.feature.detail.R
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource

/*
 * Break vectors: every status, every failure reason (which stage it stopped in), UNKNOWN with and
 * without processed pages, a failed document with no code, an unknown page count, and progress
 * only being shown for the active stage.
 */
class DetailContentMapperTest {

    private fun document(
        status: DocumentStatus,
        progress: Int = 0,
        error: DocumentError? = null,
        processedPages: Int = 0,
        pageCount: Int? = 48,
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
    )

    private fun DetailContent.stageStates(): List<StageState> = when (this) {
        is DetailContent.Processing -> stages
        is DetailContent.Failed -> stages
        is DetailContent.Ready -> stages
        DetailContent.Loading -> emptyList()
    }.map { it.state }

    @Test
    fun `extracting is active with the page being read and a bar`() {
        val content = document(DocumentStatus.EXTRACTING, progress = 50).toDetailContent() as DetailContent.Processing
        assertThat(content.percent).isEqualTo(50)
        assertThat(content.stageStates()).containsExactly(StageState.Active, StageState.Waiting)
        val extract = content.stages[0]
        assertThat(extract.detail).isEqualTo(UiText.StringResource(R.string.stage_extract_page, arrayOf(25, 48)))
        assertThat(extract.progress).isEqualTo(0.5f)
        assertThat(content.stages[1].progress).isNull()
    }

    @Test
    fun `embedding shows indexed pages and extraction as done`() {
        val content = document(DocumentStatus.EMBEDDING, progress = 62, processedPages = 30)
            .toDetailContent() as DetailContent.Processing
        assertThat(content.stageStates()).containsExactly(StageState.Done, StageState.Active)
        assertThat(content.stages[0].detail)
            .isEqualTo(UiText.StringResource(R.string.stage_extract_pages_done, arrayOf(48, 48)))
        assertThat(content.stages[1].detail)
            .isEqualTo(UiText.StringResource(R.string.stage_embed_pages, arrayOf(30, 48)))
    }

    @Test
    fun `unknown page count falls back to percentages`() {
        val content = document(DocumentStatus.EMBEDDING, progress = 10, pageCount = null)
            .toDetailContent() as DetailContent.Processing
        assertThat(content.stages[0].detail).isNull()
        assertThat(content.stages[1].detail).isEqualTo(UiText.StringResource(R.string.stage_embed_percent, arrayOf(10)))
    }

    @Test
    fun `uploading waits on both stages`() {
        assertThat(document(DocumentStatus.UPLOADING, progress = 30).toDetailContent().stageStates())
            .containsExactly(StageState.Waiting, StageState.Waiting)
    }

    @Test
    fun `ready has both stages done`() {
        val content = document(DocumentStatus.READY).toDetailContent()
        assertThat(content).isInstanceOf<DetailContent.Ready>()
        assertThat(content.stageStates()).containsExactly(StageState.Done, StageState.Done)
    }

    @ParameterizedTest
    @EnumSource(DocumentError::class, names = ["NO_TEXT", "PDF_LOCKED", "EXTRACT_FAILED", "FILE_MISSING"])
    fun `extraction failures stop at stage 1`(error: DocumentError) {
        val content = document(DocumentStatus.FAILED, error = error).toDetailContent() as DetailContent.Failed
        assertThat(content.error).isEqualTo(error)
        assertThat(content.stageStates()).containsExactly(StageState.Failed, StageState.Skipped)
    }

    @Test
    fun `embedding failure says where it stopped`() {
        val content = document(DocumentStatus.FAILED, error = DocumentError.EMBED_FAILED, processedPages = 20)
            .toDetailContent() as DetailContent.Failed
        assertThat(content.stageStates()).containsExactly(StageState.Done, StageState.Failed)
        assertThat(content.stages[1].detail)
            .isEqualTo(UiText.StringResource(R.string.stage_stopped_after_page, arrayOf(20)))
    }

    @Test
    fun `upload failure skips both stages`() {
        assertThat(document(DocumentStatus.FAILED, error = DocumentError.UPLOAD_FAILED).toDetailContent().stageStates())
            .containsExactly(StageState.Skipped, StageState.Skipped)
    }

    @Test
    fun `unknown failure is placed by processed pages`() {
        assertThat(
            document(DocumentStatus.FAILED, error = DocumentError.UNKNOWN, processedPages = 5).toDetailContent().stageStates(),
        ).containsExactly(StageState.Done, StageState.Failed)
        assertThat(
            document(DocumentStatus.FAILED, error = DocumentError.UNKNOWN, processedPages = 0).toDetailContent().stageStates(),
        ).containsExactly(StageState.Failed, StageState.Skipped)
    }

    @Test
    fun `failed without a code is unknown`() {
        val content = document(DocumentStatus.FAILED, error = null).toDetailContent() as DetailContent.Failed
        assertThat(content.error).isEqualTo(DocumentError.UNKNOWN)
    }
}
