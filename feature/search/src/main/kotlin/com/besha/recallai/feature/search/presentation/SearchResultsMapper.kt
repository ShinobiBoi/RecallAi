package com.besha.recallai.feature.search.presentation

import com.besha.recallai.core.model.SearchHit
import com.besha.recallai.feature.search.domain.buildSnippet
import com.besha.recallai.feature.search.domain.queryTerms
import kotlin.math.roundToInt

/** Groups hits by document (best document first, best passage first inside it) and builds the snippets. */
internal fun List<SearchHit>.toSearchResults(query: String): SearchResults {
    if (isEmpty()) return SearchResults.Empty
    val terms = queryTerms(query)
    val groups = sortedByDescending { it.similarity }
        .groupBy { it.documentId }
        .map { (documentId, hits) ->
            SearchResultGroupUi(
                documentId = documentId,
                title = hits.first().documentTitle,
                passages = hits.map { hit ->
                    val snippet = buildSnippet(hit.content, terms)
                    SearchPassageUi(
                        chunkId = hit.chunkId,
                        documentId = hit.documentId,
                        page = hit.page,
                        snippet = snippet.text,
                        highlights = snippet.highlights,
                        matchPercent = matchPercent(hit.similarity),
                        filledBars = filledBars(hit.similarity),
                    )
                },
            )
        }
    return SearchResults.Content(groups = groups, passageCount = size)
}

internal fun matchPercent(similarity: Float): Int = (similarity.coerceIn(0f, 1f) * 100).roundToInt()

/** 0.94 → 5, 0.86 → 4, 0.72 → 3 bars, like the design; never fewer than 1 for a shown result. */
internal fun filledBars(similarity: Float): Int =
    ((similarity - 0.45f) / 0.1f).roundToInt().coerceIn(1, 5)
