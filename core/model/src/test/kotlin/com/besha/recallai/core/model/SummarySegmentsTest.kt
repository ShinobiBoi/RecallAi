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
            MarkedSegment.Text("Spacing helps "),
            MarkedSegment.Marker(1),
            MarkedSegment.Text(", testing wins "),
            MarkedSegment.Marker(2),
            MarkedSegment.Text("."),
        )
    }

    @Test
    fun `markers at the edges and back to back`() {
        assertThat(segments("[1]Start [2][3]")).containsExactly(
            MarkedSegment.Marker(1),
            MarkedSegment.Text("Start "),
            MarkedSegment.Marker(2),
            MarkedSegment.Marker(3),
        )
    }

    @Test
    fun `markers without a key point stay text`() {
        assertThat(segments("See [0], [4] and [100] or [a] 📚[1]", keyPoints = 1)).containsExactly(
            MarkedSegment.Text("See [0], [4] and [100] or [a] 📚"),
            MarkedSegment.Marker(1),
        )
    }

    @Test
    fun `empty text has no segments`() {
        assertThat(segments("")).isEmpty()
    }
}
