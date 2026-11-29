package com.besha.recallai.core.testing

import com.besha.recallai.core.domain.repository.CollectionRepository
import com.besha.recallai.core.domain.util.CollectionError
import com.besha.recallai.core.domain.util.DataError
import com.besha.recallai.core.domain.util.EmptyResult
import com.besha.recallai.core.domain.util.Result
import com.besha.recallai.core.model.Collection
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

class FakeCollectionRepository : CollectionRepository {

    val collections = MutableStateFlow<List<Collection>>(emptyList())

    /** When set, every write fails with this error and changes nothing. */
    var failure: DataError.Network? = null
    var refreshResult: EmptyResult<DataError.Network> = Result.Success(Unit)
    var refreshCalls = 0
        private set
    var clearLocalDataCalls = 0
        private set

    val created = mutableListOf<String>()
    val renamed = mutableListOf<Pair<String, String>>()
    val deleted = mutableListOf<String>()
    private var nextId = 1
    private var clock = 1_000L

    override fun observeCollections(): Flow<List<Collection>> =
        collections.map { list -> list.sortedByDescending { it.updatedAtMillis } }

    override fun observeCollection(id: String): Flow<Collection?> =
        collections.map { list -> list.firstOrNull { it.id == id } }

    override suspend fun refresh(): EmptyResult<DataError.Network> {
        refreshCalls++
        return refreshResult
    }

    override suspend fun create(name: String): Result<Collection, CollectionError> {
        failure?.let { return Result.Error(CollectionError.Data(it)) }
        created += name
        val now = clock++
        val collection = Collection("c${nextId++}", name, emptyList(), now, now)
        collections.value = collections.value + collection
        return Result.Success(collection)
    }

    override suspend fun rename(id: String, name: String): EmptyResult<CollectionError> {
        failure?.let { return Result.Error(CollectionError.Data(it)) }
        renamed += id to name
        update(id) { it.copy(name = name) }
        return Result.Success(Unit)
    }

    override suspend fun delete(id: String): EmptyResult<DataError.Network> {
        failure?.let { return Result.Error(it) }
        deleted += id
        collections.value = collections.value.filterNot { it.id == id }
        return Result.Success(Unit)
    }

    override suspend fun addDocuments(collectionId: String, documentIds: Set<String>): EmptyResult<DataError.Network> {
        failure?.let { return Result.Error(it) }
        update(collectionId) { c -> c.copy(documentIds = (documentIds - c.documentIds.toSet()).toList() + c.documentIds) }
        return Result.Success(Unit)
    }

    override suspend fun removeDocument(collectionId: String, documentId: String): EmptyResult<DataError.Network> {
        failure?.let { return Result.Error(it) }
        update(collectionId) { c -> c.copy(documentIds = c.documentIds - documentId) }
        return Result.Success(Unit)
    }

    override suspend fun setDocumentCollections(
        documentId: String,
        collectionIds: Set<String>,
    ): EmptyResult<DataError.Network> {
        failure?.let { return Result.Error(it) }
        collections.value = collections.value.map { c ->
            val inIt = c.contains(documentId)
            val wanted = c.id in collectionIds
            when {
                wanted && !inIt -> c.copy(documentIds = listOf(documentId) + c.documentIds, updatedAtMillis = clock++)
                !wanted && inIt -> c.copy(documentIds = c.documentIds - documentId, updatedAtMillis = clock++)
                else -> c
            }
        }
        return Result.Success(Unit)
    }

    override suspend fun clearLocalData() {
        clearLocalDataCalls++
        collections.value = emptyList()
    }

    private fun update(id: String, change: (Collection) -> Collection) {
        collections.value = collections.value.map { if (it.id == id) change(it).copy(updatedAtMillis = clock++) else it }
    }
}
