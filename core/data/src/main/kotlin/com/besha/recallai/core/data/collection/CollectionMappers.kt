package com.besha.recallai.core.data.collection

import com.besha.recallai.core.data.database.CollectionDocumentEntity
import com.besha.recallai.core.data.database.CollectionEntity
import com.besha.recallai.core.data.document.parseTimestampMillis
import com.besha.recallai.core.model.Collection

internal fun CollectionDto.toEntity() = CollectionEntity(
    id = id,
    userId = userId,
    name = name,
    createdAtMillis = parseTimestampMillis(createdAt),
    updatedAtMillis = parseTimestampMillis(updatedAt),
)

internal fun CollectionDto.toLinkEntities(): List<CollectionDocumentEntity> =
    documents.distinctBy { it.documentId }.map {
        CollectionDocumentEntity(
            collectionId = id,
            documentId = it.documentId,
            addedAtMillis = parseTimestampMillis(it.addedAt),
        )
    }

/**
 * Cached rows → models. [links] are expected newest-added first (the DAO's order) and keep that order per
 * collection; links of collections not in [collections] are ignored.
 */
internal fun toCollections(
    collections: List<CollectionEntity>,
    links: List<CollectionDocumentEntity>,
): List<Collection> {
    val byCollection = links.groupBy({ it.collectionId }, { it.documentId })
    return collections.map { entity ->
        Collection(
            id = entity.id,
            name = entity.name,
            documentIds = byCollection[entity.id].orEmpty().distinct(),
            createdAtMillis = entity.createdAtMillis,
            updatedAtMillis = entity.updatedAtMillis,
        )
    }
}

/** What [com.besha.recallai.core.domain.repository.CollectionRepository.setDocumentCollections] must change. */
internal data class MembershipChange(val add: Set<String>, val remove: Set<String>) {
    val isEmpty: Boolean get() = add.isEmpty() && remove.isEmpty()
}

internal fun planMembership(current: Set<String>, wanted: Set<String>) =
    MembershipChange(add = wanted - current, remove = current - wanted)
