package com.besha.recallai.feature.search.presentation

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.prop
import com.besha.recallai.core.model.SearchHit
import org.junit.jupiter.api.Test

/*
 * Break vectors: hits from the server out of order, one document's hits split by another's, the
 * threshold edge (0.55) and a near-perfect score, an empty list.
 */
class SearchResultsMapperTest {

    private fun hit(chunk: String, doc: String, similarity: Float, page: Int = 1) = SearchHit(
        chunkId = chunk,
        documentId = doc,
        documentTitle = "Title $doc",
        page = page,
        content = "Spaced repetition helps memory.",
        similarity = similarity,
    )

    @Test
    fun `no hits means the empty state`() {
        assertThat(emptyList<SearchHit>().toSearchResults("memory")).isEqualTo(SearchResults.Empty)
    }

    @Test
    fun `documents are ordered by their best passage and passages by score`() {
        val hits = listOf(
            hit("a1", "A", 0.70f),
            hit("b1", "B", 0.90f),
            hit("a2", "A", 0.80f),
            hit("b2", "B", 0.60f),
            hit("c1", "C", 0.75f),
        )

        val content = hits.toSearchResults("memory") as SearchResults.Content

        assertThat(content.passageCount).isEqualTo(5)
        assertThat(content.groups.map { it.documentId }).containsExactly("B", "A", "C")
        assertThat(content.groups.map { group -> group.passages.map { it.chunkId } })
            .containsExactly(listOf("b1", "b2"), listOf("a2", "a1"), listOf("c1"))
        assertThat(content.groups.first().title).isEqualTo("Title B")
    }

    @Test
    fun `snippets highlight the query words`() {
        val content = listOf(hit("a1", "A", 0.8f)).toSearchResults("spaced repetition") as SearchResults.Content
        val passage = content.groups.single().passages.single()

        assertThat(passage.highlights.map { passage.snippet.substring(it) }).containsExactly("Spaced", "repetition")
    }

    @Test
    fun `match percent is the raw similarity`() {
        assertThat(matchPercent(0.55f)).isEqualTo(55)
        assertThat(matchPercent(0.94f)).isEqualTo(94)
        assertThat(matchPercent(0.999f)).isEqualTo(100)
        assertThat(matchPercent(1.2f)).isEqualTo(100)
    }

    @Test
    fun `similarity bars follow the design and stay between 1 and 5`() {
        assertThat(filledBars(0.94f)).isEqualTo(5)
        assertThat(filledBars(0.86f)).isEqualTo(4)
        assertThat(filledBars(0.72f)).isEqualTo(3)
        assertThat(filledBars(0.55f)).isEqualTo(1)
        assertThat(filledBars(0.999f)).isEqualTo(5)
        assertThat(filledBars(0f)).isEqualTo(1)
    }

    @Test
    fun `passage keeps its page and document`() {
        val content = listOf(hit("a1", "A", 0.8f, page = 12)).toSearchResults("x") as SearchResults.Content

        assertThat(content.groups.single().passages.single()).isInstanceOf<SearchPassageUi>().prop(SearchPassageUi::page)
            .isEqualTo(12)
    }
}
