package com.besha.recallai.core.data.pdf

import assertk.assertThat
import assertk.assertions.hasSize
import assertk.assertions.isEqualTo
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import org.junit.jupiter.api.Test

/*
 * Break vectors: hyphenated line breaks, ligature glyphs ("ﬁ"), extra spaces and punctuation, a passage that
 * isn't on the page, one that is only partly there, a passage found twice (first wins), the "…" of search
 * snippets, a too-short passage.
 */
class PassageMatcherTest {

    /** One glyph per character, laid out in lines of [perLine] characters, like a simple page. */
    private fun page(text: String, perLine: Int = 40): List<GlyphBox> = text.mapIndexed { i, c ->
        val line = i / perLine
        val col = i % perLine
        GlyphBox(
            text = c.toString(),
            left = col * 0.02f,
            top = line * 0.03f,
            right = col * 0.02f + 0.02f,
            bottom = line * 0.03f + 0.025f,
        )
    }

    private fun List<GlyphBox>.textOf(range: IntRange) = subList(range.first, range.last + 1).joinToString("") { it.text }

    @Test
    fun `finds a passage despite hyphenation and different spacing`() {
        val glyphs = page("Intro text. Reviews work best when re- call begins to fade. Then more.")
        val range = PassageMatcher.findGlyphs(glyphs, "reviews work best when recall begins to fade")

        assertThat(range).isNotNull()
        assertThat(glyphs.textOf(range!!)).isEqualTo("Reviews work best when re- call begins to fade")
    }

    @Test
    fun `ligature glyphs match plain letters`() {
        val glyphs = listOf("The ", "ﬁ", "rst ", "ﬁ", "nding is clear").flatMap { part ->
            if (part.length == 1) listOf(GlyphBox(part, 0f, 0f, 0.1f, 0.1f)) else page(part)
        }
        assertThat(PassageMatcher.findGlyphs(glyphs, "first finding is clear")).isNotNull()
    }

    @Test
    fun `a passage that is not on the page gives no range`() {
        assertThat(PassageMatcher.findGlyphs(page("Completely different words on this page."), "spaced repetition schedules"))
            .isNull()
    }

    @Test
    fun `a quote spanning into another column still highlights the part that is here`() {
        val glyphs = page("Expanding intervals produce stronger retention for the same total study time.")
        val quote = "Expanding intervals produce stronger retention for the same total study time. Figure 3.4 compares"
        val range = PassageMatcher.findGlyphs(glyphs, quote)

        assertThat(range).isNotNull()
        assertThat(glyphs.textOf(range!!).startsWith("Expanding intervals")).isEqualTo(true)
    }

    @Test
    fun `search snippet ellipses are ignored and the first occurrence wins`() {
        val glyphs = page("sleep consolidates memory. Later: sleep consolidates memory.")
        val range = PassageMatcher.findGlyphs(glyphs, "…sleep consolidates memory…")
        assertThat(range).isEqualTo(0..24)
    }

    @Test
    fun `too short a passage is not matched`() {
        assertThat(PassageMatcher.findGlyphs(page("a b c d e f"), "abc")).isNull()
    }

    @Test
    fun `line rectangles merge glyphs of the same line`() {
        val glyphs = page("x".repeat(100), perLine = 40)
        val rects = PassageMatcher.lineRects(glyphs, 10..90)
        assertThat(rects).hasSize(3)
        assertThat(rects[0].left).isEqualTo(10 * 0.02f)
        assertThat(rects[1].left).isEqualTo(0f)
    }
}
