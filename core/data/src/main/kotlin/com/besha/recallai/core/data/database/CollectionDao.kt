package com.besha.recallai.core.data.database

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
internal interface CollectionDao {

    @Query("SELECT * FROM collections WHERE userId = :userId ORDER BY updatedAtMillis DESC, name ASC")
    fun observeForUser(userId: String): Flow<List<CollectionEntity>>

    /** Links of the user's collections whose document is cached, newest-added first. */
    @Query(
        "SELECT cd.* FROM collection_documents cd " +
            "INNER JOIN collections c ON c.id = cd.collectionId " +
            "INNER JOIN documents d ON d.id = cd.documentId " +
            "WHERE c.userId = :userId ORDER BY cd.addedAtMillis DESC",
    )
    fun observeLinksForUser(userId: String): Flow<List<CollectionDocumentEntity>>

    @Query("SELECT * FROM collection_documents WHERE documentId = :documentId")
    suspend fun linksForDocument(documentId: String): List<CollectionDocumentEntity>

    @Upsert
    suspend fun upsert(entity: CollectionEntity)

    @Upsert
    suspend fun upsertLinks(links: List<CollectionDocumentEntity>)

    @Query("UPDATE collections SET name = :name, updatedAtMillis = :updatedAtMillis WHERE id = :id")
    suspend fun rename(id: String, name: String, updatedAtMillis: Long)

    @Query("UPDATE collections SET updatedAtMillis = :updatedAtMillis WHERE id IN (:ids)")
    suspend fun touch(ids: List<String>, updatedAtMillis: Long)

    @Query("DELETE FROM collection_documents WHERE collectionId = :collectionId AND documentId = :documentId")
    suspend fun deleteLink(collectionId: String, documentId: String)

    @Query("DELETE FROM collection_documents WHERE documentId = :documentId AND collectionId IN (:collectionIds)")
    suspend fun deleteLinksOfDocument(documentId: String, collectionIds: List<String>)

    @Query("DELETE FROM collection_documents WHERE collectionId = :collectionId")
    suspend fun deleteLinksOfCollection(collectionId: String)

    @Query("DELETE FROM collections WHERE id = :id")
    suspend fun deleteCollection(id: String)

    @Transaction
    suspend fun delete(id: String) {
        deleteLinksOfCollection(id)
        deleteCollection(id)
    }

    @Query("DELETE FROM collection_documents WHERE collectionId IN (SELECT id FROM collections WHERE userId = :userId)")
    suspend fun deleteLinksForUser(userId: String)

    @Query("DELETE FROM collections WHERE userId = :userId")
    suspend fun deleteCollectionsForUser(userId: String)

    /** Server wins: the user's cached collections and links become exactly these. */
    @Transaction
    suspend fun replaceFromServer(
        userId: String,
        collections: List<CollectionEntity>,
        links: List<CollectionDocumentEntity>,
    ) {
        deleteLinksForUser(userId)
        deleteCollectionsForUser(userId)
        collections.forEach { upsert(it) }
        upsertLinks(links)
    }

    @Query("DELETE FROM collection_documents")
    suspend fun deleteAllLinks()

    @Query("DELETE FROM collections")
    suspend fun deleteAllCollections()

    @Transaction
    suspend fun deleteAll() {
        deleteAllLinks()
        deleteAllCollections()
    }
}
