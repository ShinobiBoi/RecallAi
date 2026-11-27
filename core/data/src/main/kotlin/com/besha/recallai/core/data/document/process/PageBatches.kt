package com.besha.recallai.core.data.document.process

/**
 * The page ranges (1-based, inclusive) still to send to `ingest`: everything after [processedPages],
 * in order, at most [batchSize] pages each. A [processedPages] beyond [totalPages] means nothing is left.
 */
internal fun planBatches(totalPages: Int, processedPages: Int, batchSize: Int): List<IntRange> {
    require(batchSize > 0) { "batchSize must be positive" }
    if (totalPages <= 0) return emptyList()
    val first = processedPages.coerceIn(0, totalPages) + 1
    return (first..totalPages step batchSize).map { start -> start..minOf(start + batchSize - 1, totalPages) }
}
