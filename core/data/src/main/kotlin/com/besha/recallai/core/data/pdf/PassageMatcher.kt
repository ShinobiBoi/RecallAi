package com.besha.recallai.core.data.pdf

import java.text.Normalizer

/** A glyph run on the page (one PdfBox TextPosition) in page fractions, origin top-left. */
internal data class GlyphBox(
    val text: String,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
)

/**
 * Finds a passage among a page's glyphs (M6 viewer highlight). Both sides are reduced to lowercase letters
 * and digits (NFKC, so ligatures like "ﬁ" become "fi"): spaces, punctuation and hyphens at line breaks
 * then don't matter, which is what usually differs between extracted text and the page.
 * Pure Kotlin so it can be unit tested without PDFs.
 */
internal object PassageMatcher {

    private const val WINDOW = 48
    private const val STEP = 8
    private const val MIN_MATCH = 24

    /** Shorter passages would match by chance (a single word). */
    private const val MIN_NEEDLE = 8

    /** The range of [glyphs] that makes up the passage (or its first long piece); null when it isn't on the page. */
    fun findGlyphs(glyphs: List<GlyphBox>, passage: String): IntRange? {
        val (pageText, owners) = normalizedPage(glyphs)
        val needle = normalize(passage.replace("…", " "))
        if (needle.length < MIN_NEEDLE || pageText.isEmpty()) return null

        val found = findExact(pageText, needle) ?: findLongestEnd(pageText, needle) ?: findWindow(pageText, needle)
            ?: return null
        return owners[found.first]..owners[found.last]
    }

    private fun findExact(pageText: String, needle: String): IntRange? {
        val start = pageText.indexOf(needle)
        return if (start < 0) null else start until start + needle.length
    }

    /**
     * Not verbatim: the quote may run past the page (next page, a column break, a figure caption). Use the
     * longest start of it that is on the page, else the longest end of it.
     */
    private fun findLongestEnd(pageText: String, needle: String): IntRange? {
        var length = needle.length - STEP
        while (length >= MIN_MATCH) {
            findExact(pageText, needle.take(length))?.let { return it }
            findExact(pageText, needle.takeLast(length))?.let { return it }
            length -= STEP
        }
        return null
    }

    /** Last resort: the first window of the quote found anywhere on the page. */
    private fun findWindow(pageText: String, needle: String): IntRange? {
        var offset = 0
        while (offset + MIN_MATCH <= needle.length) {
            val piece = needle.substring(offset, minOf(needle.length, offset + WINDOW))
            findExact(pageText, piece)?.let { return it }
            offset += STEP
        }
        return null
    }

    /** One rectangle per text line covering glyphs [range], merged left to right. */
    fun lineRects(glyphs: List<GlyphBox>, range: IntRange): List<GlyphBox> {
        val lines = mutableListOf<GlyphBox>()
        for (glyph in glyphs.subList(range.first, range.last + 1)) {
            val last = lines.lastOrNull()
            val sameLine = last != null &&
                glyph.top < last.bottom && glyph.bottom > last.top &&
                glyph.left >= last.left - 0.01f
            if (sameLine) {
                lines[lines.lastIndex] = last!!.copy(
                    left = minOf(last.left, glyph.left),
                    top = minOf(last.top, glyph.top),
                    right = maxOf(last.right, glyph.right),
                    bottom = maxOf(last.bottom, glyph.bottom),
                )
            } else {
                lines += glyph.copy(text = "")
            }
        }
        return lines
    }

    fun normalize(text: String): String = buildString {
        for (c in Normalizer.normalize(text, Normalizer.Form.NFKC)) {
            if (c.isLetterOrDigit()) append(c.lowercaseChar())
        }
    }

    /** The page's normalized text, and for each character the index of the glyph it came from. */
    private fun normalizedPage(glyphs: List<GlyphBox>): Pair<String, IntArray> {
        val text = StringBuilder()
        val owners = ArrayList<Int>()
        glyphs.forEachIndexed { index, glyph ->
            for (c in normalize(glyph.text)) {
                text.append(c)
                owners += index
            }
        }
        return text.toString() to owners.toIntArray()
    }
}
