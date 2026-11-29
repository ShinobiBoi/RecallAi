package com.besha.recallai.core.domain.repository

import com.besha.recallai.core.domain.util.CollectionError
import com.besha.recallai.core.domain.util.DataError
import com.besha.recallai.core.domain.util.EmptyResult
import com.besha.recallai.core.domain.util.Result
import com.besha.recallai.core.model.Collection
import kotlinx.coroutines.flow.Flow

/**
 * Collections (M7). The server is the source of truth; the local cache backs the observe calls. Writes go to the
 * server first, then the cache. Names passed in are already validated and normalized.
 */
interface CollectionRepository {

    /** The signed-in user's collections, most recently updated first. */
    fun observeCollections(): Flow<List<Collection>>

    /** One collection; null when it doesn't exist (or was deleted). */
    fun observeCollection(id: String): Flow<Collection?>

    /** Pulls collections and their documents from the server (server wins). */
    suspend fun refresh(): EmptyResult<DataError.Network>

    suspend fun create(name: String): Result<Collection, CollectionError>

    suspend fun rename(id: String, name: String): EmptyResult<CollectionError>

    /** Deletes the collection (and its Ask thread); its documents stay in the library. */
    suspend fun delete(id: String): EmptyResult<DataError.Network>

    /** Adds [documentIds] to the collection; ids already in it are ignored. */
    suspend fun addDocuments(collectionId: String, documentIds: Set<String>): EmptyResult<DataError.Network>

    suspend fun removeDocument(collectionId: String, documentId: String): EmptyResult<DataError.Network>

    /** Puts [documentId] in exactly [collectionIds]: adds the missing links and removes the others. */
    suspend fun setDocumentCollections(documentId: String, collectionIds: Set<String>): EmptyResult<DataError.Network>

    /** Called at sign-out. */
    suspend fun clearLocalData()
}
