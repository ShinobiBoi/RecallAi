package com.besha.recallai.core.model

/**
 * A named list of the user's documents (M7). A document can be in several collections; removing it from one
 * never deletes it. [documentIds] are newest-added first.
 */
data class Collection(
    val id: String,
    val name: String,
    val documentIds: List<String>,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
) {
    val documentCount: Int get() = documentIds.size

    fun contains(documentId: String): Boolean = documentId in documentIds
}
