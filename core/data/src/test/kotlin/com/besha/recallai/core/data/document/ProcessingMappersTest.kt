package com.besha.recallai.core.data.document

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNull
import com.besha.recallai.core.data.database.DocumentEntity
import com.besha.recallai.core.model.DocumentError
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

/*
 * Break vectors (M3): error codes with odd case / whitespace / unknown values / blank, a leftover error
 * on a document that is processing again, a negative processed_pages from the server, and Realtime
 * updates that must not clobber local identity, a missing page count, or a live local upload.
 */
class ProcessingMappersTest {

    private fun entity(
        status: String = "extracting",
        progress: Int = 0,
        error: String? = null,
        processedPages: Int = 0,
        pageCount: Int? = 10,
        title: String = "T",
        createdAtMillis: Long = 42,
        isLocalOnly: Boolean = false,
    ) = DocumentEntity(
        id = "d1",
        userId = "u1",
        title = title,
        fileName = "t.pdf",
        storagePath = "u1/d1.pdf",
        sizeBytes = 10,
        pageCount = pageCount,
        status = status,
        progress = progress,
        error = error,
        createdAtMillis = createdAtMillis,
        isLocalOnly = isLocalOnly,
        processedPages = processedPages,
    )

    @ParameterizedTest(name = "\"{0}\" -> {1}")
    @CsvSource(
        "no_text, NO_TEXT",
        "' PDF_LOCKED ', PDF_LOCKED",
        "embed_failed, EMBED_FAILED",
        "upload_failed, UPLOAD_FAILED",
        "file_missing, FILE_MISSING",
        "gemini_exploded, UNKNOWN",
    )
    fun `error codes map safely`(raw: String, expected: DocumentError) {
        assertThat(raw.toDocumentError()).isEqualTo(expected)
    }

    @Test
    fun `blank and null error codes mean no error`() {
        assertThat("  ".toDocumentError()).isNull()
        assertThat((null as String?).toDocumentError()).isNull()
    }

    @Test
    fun `error wire names round-trip`() {
        DocumentError.entries.forEach { assertThat(it.wireName.toDocumentError()).isEqualTo(it) }
    }

    @Test
    fun `a failed row without a code shows unknown`() {
        assertThat(entity(status = "failed", error = null).toDocument().error).isEqualTo(DocumentError.UNKNOWN)
    }

    @Test
    fun `a leftover error is hidden while the document is processing again`() {
        assertThat(entity(status = "embedding", error = "embed_failed").toDocument().error).isNull()
    }

    @Test
    fun `negative processed pages from the server become 0`() {
        val dto = DocumentDto(
            id = "d1", userId = "u1", title = "T", fileName = "t.pdf", storagePath = "p", sizeBytes = 1,
            status = "embedding", createdAt = "2026-11-24T15:12:03Z", processedPages = -3,
        )
        assertThat(dto.toEntity().processedPages).isEqualTo(0)
    }

    @Test
    fun `a realtime update takes status, progress and pages but keeps local identity`() {
        val local = entity(status = "extracting", progress = 40, createdAtMillis = 42, isLocalOnly = true)
        val server = entity(
            status = "embedding",
            progress = 62,
            processedPages = 20,
            title = "Renamed",
            createdAtMillis = 0, // a Realtime timestamp that didn't parse
        )

        val merged = mergeServerChange(local = local, server = server)

        assertThat(merged.status).isEqualTo("embedding")
        assertThat(merged.progress).isEqualTo(62)
        assertThat(merged.processedPages).isEqualTo(20)
        assertThat(merged.title).isEqualTo("Renamed")
        assertThat(merged.createdAtMillis).isEqualTo(42)
        assertThat(merged.isLocalOnly).isFalse()
    }

    @Test
    fun `a realtime update without a page count keeps the local one`() {
        val merged = mergeServerChange(local = entity(pageCount = 48), server = entity(pageCount = null))
        assertThat(merged.pageCount).isEqualTo(48)
    }

    @Test
    fun `a realtime 'uploading' never overwrites this device's upload state`() {
        val local = entity(status = "failed", error = "upload_failed")
        assertThat(mergeServerChange(local = local, server = entity(status = "uploading"))).isEqualTo(local)
    }
}
