package com.besha.recallai.core.data.chat

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import org.junit.jupiter.api.Test

/*
 * Break vectors: CRLF line endings, multi-line data, comments and unknown fields, an event with no data,
 * a stream that ends without the final blank line, a value with no space after the colon, emoji in data.
 */
class SseParserTest {

    private fun parse(vararg lines: String): List<SseEvent> {
        val parser = SseParser()
        return lines.mapNotNull(parser::feed) + listOfNotNull(parser.finish())
    }

    @Test
    fun `events are split at blank lines and keep their names`() {
        val events = parse(
            "event: start", """data: {"sources":6}""", "",
            "event: token", """data: {"text":"Hi 👋"}""", "",
        )
        assertThat(events).containsExactly(
            SseEvent("start", """{"sources":6}"""),
            SseEvent("token", """{"text":"Hi 👋"}"""),
        )
    }

    @Test
    fun `CRLF endings, comments and unknown fields are ignored`() {
        val events = parse(": keep-alive\r", "id: 7\r", "event: done\r", "data:{}\r", "\r")
        assertThat(events).containsExactly(SseEvent("done", "{}"))
    }

    @Test
    fun `several data lines are joined with a line break`() {
        assertThat(parse("data: a", "data: b", "")).containsExactly(SseEvent("message", "a\nb"))
    }

    @Test
    fun `an event without data is dropped`() {
        assertThat(parse("event: ping", "")).containsExactly()
    }

    @Test
    fun `the last event still counts when the stream ends without a blank line`() {
        val parser = SseParser()
        assertThat(parser.feed("event: done")).isNull()
        assertThat(parser.feed("data: {}")).isNull()
        assertThat(parser.finish()).isEqualTo(SseEvent("done", "{}"))
        assertThat(parser.finish()).isNull()
    }
}
