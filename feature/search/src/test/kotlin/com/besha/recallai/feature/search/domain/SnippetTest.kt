package com.besha.recallai.feature.search.domain

import assertk.all
import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.containsExactly
import assertk.assertions.endsWith
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isLessThanOrEqualTo
import assertk.assertions.isNotEmpty
import assertk.assertions.isTrue
import assertk.assertions.startsWith
import org.junit.jupiter.api.Test

/*
 * Break vectors: stop-word-only and short queries, numbers, accented / RTL / emoji text, a passage with
 * no space to cut at (surrogate pairs), a match at the very end, newlines and runs of spaces, word forms
 * (prefix rules) and look-alike short words, passages shorter than the window.
 */
class SnippetTest {

    private fun Snippet.highlightedWords() = highlights.map { text.substring(it) }

    @Test
    fun `query terms drop stop words and short words but keep numbers`() {
        assertThat(queryTerms("How to remember things longer")).containsExactly("remember", "longer")
        assertThat(queryTerms("Page 7 of the 2024 REPORT, report")).containsExactly("page", "7", "2024", "report")
        assertThat(queryTerms("what is the")).isEmpty()
        assertThat(queryTerms("  ")).isEmpty()
    }

    @Test
    fun `query terms keep accented and non-Latin words`() {
        assertThat(queryTerms("Café résumé")).containsExactly("café", "résumé")
        assertThat(queryTerms("ذاكرة طويلة")).containsExactly("ذاكرة", "طويلة")
        assertThat(queryTerms("sleep 😴 memory")).containsExactly("sleep", "memory")
    }

    @Test
    fun `word forms match but short look-alikes do not`() {
        assertThat(matchesTerm("remembering", "remember")).isTrue()
        assertThat(matchesTerm("memories", "memory")).isTrue()
        assertThat(matchesTerm("tests", "test")).isTrue()
        assertThat(matchesTerm("sleeve", "sleep")).isFalse()
        assertThat(matchesTerm("car", "cat")).isFalse()
        assertThat(matchesTerm("memorandum", "memory")).isFalse()
    }

    @Test
    fun `a short passage is shown whole with its matches highlighted`() {
        val snippet = buildSnippet("Testing yourself beats\n\n  rereading.", listOf("testing", "rereading"))

        assertThat(snippet.text).isEqualTo("Testing yourself beats rereading.")
        assertThat(snippet.highlightedWords()).containsExactly("Testing", "rereading")
    }

    @Test
    fun `a paraphrase hit with no shared word starts at the beginning`() {
        val content = "Alpha beta gamma delta. ".repeat(30)
        val snippet = buildSnippet(content, listOf("memory"))

        assertThat(snippet.highlights).isEmpty()
        assertThat(snippet.text).all {
            startsWith("Alpha")
            endsWith("…")
        }
        assertThat(snippet.text.length).isLessThanOrEqualTo(241)
    }

    @Test
    fun `the window moves to where the query words are`() {
        val filler = "lorem ipsum dolor sit amet ".repeat(15)
        val content = filler + "spaced repetition works because spacing helps memory " + filler

        val snippet = buildSnippet(content, listOf("spaced", "repetition"))

        assertThat(snippet.text).all {
            startsWith("…")
            endsWith("…")
            contains("spaced repetition works")
        }
        assertThat(snippet.highlightedWords()).containsExactly("spaced", "repetition", "spacing")
        assertThat(snippet.text.length).isLessThanOrEqualTo(242)
    }

    @Test
    fun `a match in the last words is kept and nothing is added after the end`() {
        val content = "lorem ipsum dolor sit amet ".repeat(20) + "final conclusion"

        val snippet = buildSnippet(content, listOf("conclusion"))

        assertThat(snippet.text).all {
            startsWith("…")
            endsWith("final conclusion")
        }
        assertThat(snippet.highlightedWords()).containsExactly("conclusion")
    }

    @Test
    fun `highlights always point at whole matched words inside the snippet`() {
        val content = ("Memories fade. Remembering takes effort; memory works best when tested. ").repeat(8)

        val snippet = buildSnippet(content, listOf("memory", "remember"))

        assertThat(snippet.highlights).isNotEmpty()
        snippet.highlightedWords().forEach { word ->
            assertThat(word.lowercase() in setOf("memories", "remembering", "memory")).isTrue()
        }
    }

    @Test
    fun `right-to-left text is highlighted by the same rules`() {
        val content = "الذاكرة طويلة المدى تحتاج إلى مراجعة منتظمة"

        val snippet = buildSnippet(content, queryTerms("مراجعة"))

        assertThat(snippet.highlightedWords()).containsExactly("مراجعة")
    }

    @Test
    fun `emoji text without spaces is never cut inside a character`() {
        val content = "😀".repeat(200)

        val snippet = buildSnippet(content, listOf("smile"))

        val body = snippet.text.removeSuffix("…")
        assertThat(body.first().isHighSurrogate()).isTrue()
        assertThat(body.last().isLowSurrogate()).isTrue()
        assertThat(snippet.highlights).isEmpty()
    }
}
