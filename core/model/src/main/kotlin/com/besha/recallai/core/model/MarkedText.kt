package com.besha.recallai.core.model

/**
 * A piece of text with `[n]` markers (summaries in M4, chat answers in M6): plain text, or a marker that
 * points at item [Marker.number] (1-based) of the key points or citations.
 */
sealed interface MarkedSegment {
    data class Text(val text: String) : MarkedSegment
    data class Marker(val number: Int) : MarkedSegment
}

private val MARKER = Regex("""\[(\d{1,2})]""")

/** Splits [text] at `[n]` markers. A marker outside 1..[itemCount] stays plain text. */
fun markedSegments(text: String, itemCount: Int): List<MarkedSegment> {
    val segments = mutableListOf<MarkedSegment>()
    val plain = StringBuilder()
    var last = 0
    for (match in MARKER.findAll(text)) {
        plain.append(text, last, match.range.first)
        val number = match.groupValues[1].toInt()
        if (number in 1..itemCount) {
            if (plain.isNotEmpty()) segments += MarkedSegment.Text(plain.toString())
            plain.clear()
            segments += MarkedSegment.Marker(number)
        } else {
            plain.append(match.value)
        }
        last = match.range.last + 1
    }
    plain.append(text, last, text.length)
    if (plain.isNotEmpty()) segments += MarkedSegment.Text(plain.toString())
    return segments
}
