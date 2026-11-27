package com.besha.recallai.feature.library.presentation

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import com.besha.recallai.core.designsystem.util.UiText
import com.besha.recallai.core.model.Document
import com.besha.recallai.core.model.DocumentStatus
import com.besha.recallai.feature.library.R
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

/*
 * Break vectors: the page shown while extracting at 0 %, mid-way and 100 % (never page 0 or past the
 * end), one-page documents, an unknown or zero page count, and Ready having no line.
 */
class DocumentStatusLineTest {

    private fun document(status: DocumentStatus, progress: Int = 0, pageCount: Int? = 41) = Document(
        id = "1",
        title = "T",
        fileName = "t.pdf",
        sizeBytes = 1,
        pageCount = pageCount,
        status = status,
        progress = progress,
        createdAtMillis = 0,
    )

    @ParameterizedTest(name = "{0}% of {1} pages -> page {2}")
    @CsvSource("0, 41, 1", "21, 41, 9", "99, 41, 41", "100, 41, 41", "0, 1, 1", "100, 1, 1")
    fun `extracting shows the page being read`(progress: Int, pages: Int, expectedPage: Int) {
        assertThat(document(DocumentStatus.EXTRACTING, progress, pages).statusLine())
            .isEqualTo(UiText.StringResource(R.string.row_extracting_page, arrayOf(expectedPage, pages)))
    }

    @Test
    fun `extracting without a page count shows the stage only`() {
        assertThat(document(DocumentStatus.EXTRACTING, 50, pageCount = null).statusLine())
            .isEqualTo(UiText.StringResource(R.string.row_extracting))
        assertThat(document(DocumentStatus.EXTRACTING, 50, pageCount = 0).statusLine())
            .isEqualTo(UiText.StringResource(R.string.row_extracting))
    }

    @Test
    fun `embedding shows the percentage`() {
        assertThat(document(DocumentStatus.EMBEDDING, 62).statusLine())
            .isEqualTo(UiText.StringResource(R.string.row_embedding, arrayOf(62)))
    }

    @Test
    fun `ready has no status line`() {
        assertThat(document(DocumentStatus.READY).statusLine()).isNull()
    }
}
