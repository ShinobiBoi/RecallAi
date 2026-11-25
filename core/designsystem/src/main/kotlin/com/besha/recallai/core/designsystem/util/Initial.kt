package com.besha.recallai.core.designsystem.util

import java.text.BreakIterator

/**
 * Avatar letter: the first user-perceived character, upper-cased. Taken as a whole grapheme
 * so an emoji or accented letter is never cut in half. Blank input gives "".
 */
fun String.initialGrapheme(): String {
    val source = trim()
    if (source.isEmpty()) return ""
    val graphemes = BreakIterator.getCharacterInstance().apply { setText(source) }
    return source.substring(0, graphemes.next()).uppercase()
}
