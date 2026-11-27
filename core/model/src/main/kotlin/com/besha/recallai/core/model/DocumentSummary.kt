package com.besha.recallai.core.model

/**
 * The AI summary of a document (M4). [text] contains `[n]` markers that point at `keyPoints[n - 1]`;
 * use [summarySegments] to split it for display.
 */
data class DocumentSummary(
    val text: String,
    val keyPoints: List<KeyPoint>,
)

/** One key point and the page that supports it (1-based). */
data class KeyPoint(
    val text: String,
    val page: Int,
)

/** A piece of [DocumentSummary.text]: plain text, or a marker for key point [Marker.number]. */
sealed interface SummarySegment {
    data class Text(val text: String) : SummarySegment
    data class Marker(val number: Int) : SummarySegment
}

private val MARKER = Regex("""\[(\d{1,2})]""")

/** Splits the text at `[n]` markers. A marker without a matching key point stays plain text. */
fun DocumentSummary.summarySegments(): List<SummarySegment> {
    val segments = mutableListOf<SummarySegment>()
    val plain = StringBuilder()
    var last = 0
    for (match in MARKER.findAll(text)) {
        plain.append(text, last, match.range.first)
        val number = match.groupValues[1].toInt()
        if (number in 1..keyPoints.size) {
            if (plain.isNotEmpty()) segments += SummarySegment.Text(plain.toString())
            plain.clear()
            segments += SummarySegment.Marker(number)
        } else {
            plain.append(match.value)
        }
        last = match.range.last + 1
    }
    plain.append(text, last, text.length)
    if (plain.isNotEmpty()) segments += SummarySegment.Text(plain.toString())
    return segments
}
