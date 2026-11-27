package com.besha.recallai.core.data.search

import assertk.assertThat
import assertk.assertions.isEqualTo
import org.junit.jupiter.api.Test

/* Break vectors: tabs/newlines/runs of spaces in queries, mixed case, scores just outside 0..1. */
class SearchMappersTest {

    @Test
    fun `queries are trimmed and single-spaced, and recents ignore case`() {
        assertThat("  Sleep \t and\n\nmemory ".cleanQuery()).isEqualTo("Sleep and memory")
        assertThat("SLEEP  and memory".normalizedQuery()).isEqualTo("sleep and memory".normalizedQuery())
    }

    @Test
    fun `similarity from the server is kept inside 0 to 1`() {
        val dto = SearchResultDto("c", "d", "T", page = 2, content = "x", similarity = 1.0000002)
        assertThat(dto.toSearchHit().similarity).isEqualTo(1f)
        assertThat(dto.copy(similarity = -0.1).toSearchHit().similarity).isEqualTo(0f)
        assertThat(dto.copy(similarity = 0.72).toSearchHit().similarity).isEqualTo(0.72f)
    }
}
