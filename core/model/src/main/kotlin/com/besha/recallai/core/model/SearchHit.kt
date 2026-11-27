package com.besha.recallai.core.model

/**
 * One passage that matched a search by meaning (M5).
 * [similarity] is the cosine similarity of the query and the passage, 0..1 (higher is closer).
 */
data class SearchHit(
    val chunkId: String,
    val documentId: String,
    val documentTitle: String,
    val page: Int,
    val content: String,
    val similarity: Float,
)
