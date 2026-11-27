package com.besha.recallai.core.data.chat

/** One server-sent event: its `event:` name (default "message") and its `data:` lines joined by "\n". */
internal data class SseEvent(val name: String, val data: String)

/**
 * Turns SSE lines into events (the parts of the spec the chat function uses): `event:` and `data:` fields,
 * `:` comment lines, a blank line ends an event, and a trailing "\r" is dropped (CRLF streams).
 */
internal class SseParser {
    private var name: String? = null
    private val data = StringBuilder()
    private var hasData = false

    /** Feeds one line (without its line break); returns the event this line completed, if any. */
    fun feed(rawLine: String): SseEvent? {
        val line = rawLine.removeSuffix("\r")
        if (line.isEmpty()) return dispatch()
        if (line.startsWith(":")) return null
        val colon = line.indexOf(':')
        val field = if (colon < 0) line else line.substring(0, colon)
        var value = if (colon < 0) "" else line.substring(colon + 1)
        if (value.startsWith(" ")) value = value.substring(1)
        when (field) {
            "event" -> name = value
            "data" -> {
                if (hasData) data.append('\n')
                data.append(value)
                hasData = true
            }
        }
        return null
    }

    /** Call when the stream ends: a last event without its blank line still counts. */
    fun finish(): SseEvent? = dispatch()

    private fun dispatch(): SseEvent? {
        val event = if (hasData) SseEvent(name ?: "message", data.toString()) else null
        name = null
        data.clear()
        hasData = false
        return event
    }
}
