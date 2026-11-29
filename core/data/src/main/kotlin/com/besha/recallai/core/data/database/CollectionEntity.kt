package com.besha.recallai.core.data.database

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Cached `collections` row (M7). */
@Entity(
    tableName = "collections",
    indices = [Index(value = ["userId"])],
)
internal data class CollectionEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val name: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
)

/**
 * Cached `collection_documents` link (M7). No Room foreign keys on purpose: a refresh can bring links to
 * documents this device hasn't cached yet. Reads join with `documents`, so a link to a missing or deleted
 * document is simply not shown, and the next refresh removes it.
 */
@Entity(
    tableName = "collection_documents",
    primaryKeys = ["collectionId", "documentId"],
    indices = [Index(value = ["documentId"])],
)
internal data class CollectionDocumentEntity(
    val collectionId: String,
    val documentId: String,
    val addedAtMillis: Long,
)
