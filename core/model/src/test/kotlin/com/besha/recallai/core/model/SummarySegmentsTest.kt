package com.besha.recallai.core.model

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import org.junit.jupiter.api.Test

/*
 * Break vectors: markers at the start, end and back to back, a marker with no matching key point,
 * [0], three-digit numbers, brackets that aren't markers, emoji next to a marker, and empty text.
 */
class SummarySegmentsTest {

    private fun segments(text: String, keyPoints: Int = 3) =
        DocumentSummary(text, List(keyPoints) { KeyPoint("p$it", it + 1) }).summarySegments()

    @Test
    fun `markers split the text`() {
        assertThat(segments("Spacing helps [1], testing wins [2].")).containsExactly(
            SummarySegment.Text("Spacing helps "),
            SummarySegment.Marker(1),
            SummarySegment.Text(", testing wins "),
            SummarySegment.Marker(2),
            SummarySegment.Text("."),
        )
    }

    @Test
    fun `markers at the edges and back to back`() {
        assertThat(segments("[1]Start [2][3]")).containsExactly(
            SummarySegment.Marker(1),
            SummarySegment.Text("Start "),
            SummarySegment.Marker(2),
            SummarySegment.Marker(3),
        )
    }

    @Test
    fun `markers without a key point stay text`() {
        assertThat(segments("See [0], [4] and [100] or [a] 📚[1]", keyPoints = 1)).containsExactly(
            SummarySegment.Text("See [0], [4] and [100] or [a] 📚"),
            SummarySegment.Marker(1),
        )
    }

    @Test
    fun `empty text has no segments`() {
        assertThat(segments("")).isEmpty()
    }
}
