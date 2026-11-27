package com.besha.recallai.core.data.document

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNull
import assertk.assertions.isTrue
import com.besha.recallai.core.data.database.DocumentEntity
import com.besha.recallai.core.model.DocumentSummary
import com.besha.recallai.core.model.KeyPoint
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

/*
 * Break vectors: a summary that round-trips server → Room → model, JSON from a newer server (extra keys),
 * malformed / blank / empty-text JSON, key points with page 0 or blank text, unicode text, the
 * summary-failed flag on every status, a negative chunk count, and Realtime merges carrying the summary.
 */
class SummaryMappersTest {

    private fun dto(
        status: String = "ready",
        summary: SummaryDto? = null,
        summaryError: String? = null,
        chunkCount: Int = 0,
    ) = DocumentDto(
        id = "d1",
        userId = "u1",
        title = "T",
        fileName = "t.pdf",
        storagePath = "u1/d1.pdf",
        sizeBytes = 10,
        status = status,
        summary = summary,
        summaryError = summaryError,
        chunkCount = chunkCount,
    )

    private fun entity(status: String = "ready", summaryJson: String? = null, summaryError: String? = null) = DocumentEntity(
        id = "d1",
        userId = "u1",
        title = "T",
        fileName = "t.pdf",
        storagePath = "u1/d1.pdf",
        sizeBytes = 10,
        pageCount = 3,
        status = status,
        progress = 100,
        error = null,
        createdAtMillis = 0,
        isLocalOnly = false,
        summaryJson = summaryJson,
        summaryError = summaryError,
    )

    @Test
    fun `a server summary survives the trip through Room`() {
        val server = SummaryDto("Café ☕ notes [1].", listOf(KeyPointDto("Spacing 📚", 12)))
        val document = dto(summary = server, chunkCount = 27).toEntity().toDocument()
        assertThat(document.summary).isEqualTo(DocumentSummary("Café ☕ notes [1].", listOf(KeyPoint("Spacing 📚", 12))))
        assertThat(document.chunkCount).isEqualTo(27)
        assertThat(document.summaryFailed).isFalse()
    }

    @Test
    fun `json from a newer server with extra keys still reads`() {
        val json = """{"text":"Hi","key_points":[{"text":"A","page":2,"score":0.9}],"version":2}"""
        assertThat(json.toDocumentSummary()).isEqualTo(DocumentSummary("Hi", listOf(KeyPoint("A", 2))))
    }

    @ParameterizedTest
    @ValueSource(strings = ["", "   ", "not json", "{\"key_points\":[]}", "{\"text\":\"  \",\"key_points\":[]}", "[]"])
    fun `malformed or empty summaries map to null`(json: String) {
        assertThat(json.toDocumentSummary()).isNull()
    }

    @Test
    fun `key points without text or with an impossible page are dropped`() {
        val json = """{"text":"Hi","key_points":[{"text":" ","page":2},{"text":"B","page":0},{"text":" C ","page":3}]}"""
        assertThat(json.toDocumentSummary()!!.keyPoints).containsExactly(KeyPoint("C", 3))
    }

    @Test
    fun `summary failed shows only on a ready document without a summary`() {
        assertThat(entity(summaryError = SUMMARY_FAILED).toDocument().summaryFailed).isTrue()
        assertThat(entity(status = "summarizing", summaryError = SUMMARY_FAILED).toDocument().summaryFailed).isFalse()
        val withSummary = entity(summaryJson = """{"text":"Hi","key_points":[]}""", summaryError = SUMMARY_FAILED)
        assertThat(withSummary.toDocument().summaryFailed).isFalse()
        assertThat(entity().toDocument().summaryFailed).isFalse()
    }

    @Test
    fun `a negative chunk count is clamped`() {
        assertThat(dto(chunkCount = -3).toEntity().chunkCount).isEqualTo(0)
    }

    @Test
    fun `a realtime update brings the summary, its error and the chunk count`() {
        val local = entity(status = "summarizing")
        val server = dto(summary = SummaryDto("Hi", emptyList()), chunkCount = 20).toEntity()
        val merged = mergeServerChange(local = local, server = server)
        assertThat(merged.summaryJson.toDocumentSummary()).isEqualTo(DocumentSummary("Hi", emptyList()))
        assertThat(merged.chunkCount).isEqualTo(20)
        assertThat(mergeServerChange(local, dto(summaryError = SUMMARY_FAILED).toEntity()).summaryError)
            .isEqualTo(SUMMARY_FAILED)
    }
}
