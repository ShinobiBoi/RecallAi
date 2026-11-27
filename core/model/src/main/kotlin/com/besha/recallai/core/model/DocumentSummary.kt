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

/** Splits the text at `[n]` markers. A marker without a matching key point stays plain text. */
fun DocumentSummary.summarySegments(): List<MarkedSegment> = markedSegments(text, keyPoints.size)
