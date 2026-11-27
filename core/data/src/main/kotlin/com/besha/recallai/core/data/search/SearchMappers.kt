package com.besha.recallai.core.data.search

import com.besha.recallai.core.model.SearchHit

internal fun SearchResultDto.toSearchHit() = SearchHit(
    chunkId = chunkId,
    documentId = documentId,
    documentTitle = title,
    page = page,
    content = content,
    similarity = similarity.toFloat().coerceIn(0f, 1f),
)

private val WHITESPACE = Regex("\\s+")

/** Trimmed with single spaces; what is searched and shown in recents. */
internal fun String.cleanQuery(): String = trim().replace(WHITESPACE, " ")

/** Key that makes "Sleep  Memory" and "sleep memory" one recent search. */
internal fun String.normalizedQuery(): String = cleanQuery().lowercase()
