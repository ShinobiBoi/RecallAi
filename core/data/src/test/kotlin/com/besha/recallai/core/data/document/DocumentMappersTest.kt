package com.besha.recallai.core.data.document

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNull
import com.besha.recallai.core.model.DocumentStatus
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

/*
 * Break vectors: status strings with odd case / whitespace / unknown values, Postgres timestamp
 * variants (micro-seconds, "+00:00", "Z", garbage), progress outside 0–100, and file names that are
 * only an extension, upper-case, or have spaces and emoji.
 */
class DocumentMappersTest {

    private fun dto(status: String = "ready", progress: Int = 0, createdAt: String = "2026-11-24T15:12:03.349123+00:00") =
        DocumentDto(
            id = "d1",
            userId = "u1",
            title = "T",
            fileName = "t.pdf",
            storagePath = "u1/d1.pdf",
            sizeBytes = 10,
            pageCount = null,
            status = status,
            progress = progress,
            createdAt = createdAt,
        )

    @ParameterizedTest(name = "\"{0}\" -> {1}")
    @CsvSource(
        "uploading, UPLOADING",
        "' Ready ', READY",
        "SUMMARIZING, SUMMARIZING",
        "ocr, FAILED",
        "'', FAILED",
    )
    fun `status strings map safely`(raw: String, expected: DocumentStatus) {
        assertThat(raw.toDocumentStatus()).isEqualTo(expected)
    }

    @Test
    fun `wire names round-trip for every status`() {
        DocumentStatus.entries.forEach { assertThat(it.wireName.toDocumentStatus()).isEqualTo(it) }
    }

    @ParameterizedTest(name = "\"{0}\" -> {1}")
    @CsvSource(
        "2026-11-24T15:12:03.349123+00:00, 1795533123349",
        "2026-11-24T15:12:03Z, 1795533123000",
        "2026-11-24T17:12:03+02:00, 1795533123000",
        "not a date, 0",
    )
    fun `timestamps parse to epoch millis`(raw: String, expected: Long) {
        assertThat(parseTimestampMillis(raw)).isEqualTo(expected)
    }

    @Test
    fun `dto to entity clamps progress, normalises status and is never local-only`() {
        val entity = dto(status = "Weird", progress = 250).toEntity()
        assertThat(entity.status).isEqualTo("failed")
        assertThat(entity.progress).isEqualTo(100)
        assertThat(entity.isLocalOnly).isFalse()
        assertThat(entity.pageCount).isNull()
        assertThat(dto(progress = -5).toEntity().progress).isEqualTo(0)
    }

    @ParameterizedTest(name = "\"{0}\" -> \"{1}\"")
    @CsvSource(
        "Lecture 3.pdf, Lecture 3",
        "REPORT.PDF, REPORT",
        "'  📚 Notes .pdf ', 📚 Notes",
        "archive.tar.pdf, archive.tar",
        "no-extension, no-extension",
        ".pdf, Untitled",
        "'   ', Untitled",
    )
    fun `title comes from the file name`(fileName: String, expected: String) {
        assertThat(titleFromFileName(fileName)).isEqualTo(expected)
    }
}
