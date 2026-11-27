package com.besha.recallai.feature.search.domain

import java.util.Locale

/** A short passage to show for a search hit, with the query words to highlight (character ranges in [text]). */
data class Snippet(
    val text: String,
    val highlights: List<IntRange>,
)

private val WORD = Regex("[\\p{L}\\p{N}]+")
private val WHITESPACE = Regex("\\s+")
private const val ELLIPSIS = "…"

/** Characters of context kept before the first highlighted word. */
private const val LEAD_IN = 40

/** Short words that say nothing about meaning; they are never highlighted. English only for the MVP. */
private val STOP_WORDS = setOf(
    "the", "and", "for", "are", "but", "not", "you", "your", "with", "this", "that", "these", "those", "from",
    "was", "were", "has", "have", "had", "how", "what", "when", "where", "which", "who", "why", "can", "could",
    "should", "would", "will", "about", "into", "than", "then", "there", "their", "them", "they", "its", "our",
    "all", "any", "some", "more", "most", "does", "did", "doing", "been", "being", "also", "just", "only",
    "very", "out", "off", "over", "under", "again", "each", "other", "such", "own", "same", "too", "her", "his",
    "him", "she", "one", "get", "got", "way", "things", "thing",
)

/** The words of [query] worth highlighting: lowercase, at least 3 characters (or a number), no stop words. */
fun queryTerms(query: String): List<String> =
    WORD.findAll(query.lowercase(Locale.ROOT))
        .map { it.value }
        .filter { (it.length >= 3 || it.all(Char::isDigit)) && it !in STOP_WORDS }
        .distinct()
        .toList()

/**
 * Whether [word] (lowercase) is a form of [term]: "remembering" for "remember", "memories" for "memory",
 * "spacing" for "spaced". Both are cut to a rough English stem; "sleeve" stays apart from "sleep" and
 * "memorandum" from "memory".
 */
internal fun matchesTerm(word: String, term: String): Boolean = word == term || stem(word) == stem(term)

/** Drops one common English ending, keeping at least 3 letters. Words in other languages pass through. */
private fun stem(word: String): String {
    fun cut(suffix: String, replacement: String = ""): String? =
        if (word.length - suffix.length >= 3 && word.endsWith(suffix)) {
            word.dropLast(suffix.length) + replacement
        } else {
            null
        }
    return cut("ies", "y")
        ?: cut("ing")
        ?: cut("ed")
        ?: cut("ly")
        ?: cut("es")
        ?: (if (!word.endsWith("ss")) cut("s") else null)
        ?: word
}

/**
 * Picks the window of at most [maxChars] characters of [content] that holds the most [terms], cut at word
 * edges with "…" where text was cut, and the ranges of the words to highlight inside it. With no matching
 * word (a paraphrase hit) the window starts at the beginning of the passage.
 */
fun buildSnippet(content: String, terms: List<String>, maxChars: Int = 240): Snippet {
    val text = content.replace(WHITESPACE, " ").trim()
    val hits = WORD.findAll(text)
        .filter { match ->
            val word = match.value.lowercase(Locale.ROOT)
            terms.any { matchesTerm(word, it) }
        }
        .map { it.range }
        .toList()

    if (text.length <= maxChars) return Snippet(text, hits)

    var start = bestWindowStart(hits, text.length, maxChars)
    var end = minOf(text.length, start + maxChars)
    // Cut at word edges: skip a partial first word, drop a partial last word.
    if (start > 0 && !text[start - 1].isWhitespace()) {
        val nextSpace = text.indexOf(' ', start)
        if (nextSpace in (start + 1) until end) start = nextSpace + 1
    }
    if (end < text.length && !text[end].isWhitespace()) {
        val lastSpace = text.lastIndexOf(' ', end - 1)
        if (lastSpace > start) end = lastSpace
    }
    // Never split a surrogate pair (emoji) when there was no space to cut at.
    if (start in 1 until text.length && text[start].isLowSurrogate()) start++
    if (end in 1 until text.length && text[end - 1].isHighSurrogate()) end--

    val body = text.substring(start, end).trim()
    val bodyStart = start + text.substring(start, end).indexOf(body)
    val prefix = if (bodyStart > 0) ELLIPSIS else ""
    val suffix = if (bodyStart + body.length < text.length) ELLIPSIS else ""
    val offset = prefix.length - bodyStart
    val highlights = hits
        .filter { it.first >= bodyStart && it.last < bodyStart + body.length }
        .map { (it.first + offset)..(it.last + offset) }
    return Snippet(prefix + body + suffix, highlights)
}

/** Start of the [maxChars] window that covers the most hits (earliest on a tie), with a little lead-in. */
private fun bestWindowStart(hits: List<IntRange>, length: Int, maxChars: Int): Int {
    if (hits.isEmpty()) return 0
    var bestStart = 0
    var bestCount = -1
    for (hit in hits) {
        val start = (hit.first - LEAD_IN).coerceIn(0, maxOf(0, length - maxChars))
        val end = start + maxChars
        val count = hits.count { it.first >= start && it.last < end }
        if (count > bestCount) {
            bestCount = count
            bestStart = start
        }
    }
    return bestStart
}
