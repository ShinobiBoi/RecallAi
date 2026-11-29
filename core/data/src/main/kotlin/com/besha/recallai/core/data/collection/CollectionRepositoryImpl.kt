package com.besha.recallai.core.data.collection

import com.besha.recallai.core.data.chat.collectionScopeKey
import com.besha.recallai.core.data.database.ChatDao
import com.besha.recallai.core.data.database.CollectionDao
import com.besha.recallai.core.data.database.CollectionDocumentEntity
import com.besha.recallai.core.data.document.DocumentRemoteDataSource
import com.besha.recallai.core.domain.repository.CollectionRepository
import com.besha.recallai.core.domain.util.CollectionError
import com.besha.recallai.core.domain.util.CollectionNameError
import com.besha.recallai.core.domain.util.DataError
import com.besha.recallai.core.domain.util.EmptyResult
import com.besha.recallai.core.domain.util.Result
import com.besha.recallai.core.model.Collection
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import java.time.Clock
import javax.inject.Inject

/**
 * Supabase is the source of truth; Room caches collections and their links (PLAN §5). Every write goes to the
 * server first and then to the cache, so the UI never shows a change the server refused.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class CollectionRepositoryImpl @Inject constructor(
    private val remote: CollectionRemoteDataSource,
    private val users: DocumentRemoteDataSource,
    private val dao: CollectionDao,
    private val chatDao: ChatDao,
    private val clock: Clock,
) : CollectionRepository {

    override fun observeCollections(): Flow<List<Collection>> = users.userId.flatMapLatest { userId ->
        if (userId == null) {
            flowOf(emptyList())
        } else {
            combine(dao.observeForUser(userId), dao.observeLinksForUser(userId)) { collections, links ->
                toCollections(collections, links)
            }
        }
    }

    override fun observeCollection(id: String): Flow<Collection?> =
        observeCollections().map { list -> list.firstOrNull { it.id == id } }.distinctUntilChanged()

    override suspend fun refresh(): EmptyResult<DataError.Network> {
        val userId = users.currentUserId() ?: return Result.Error(DataError.Network.UNAUTHORIZED)
        return when (val result = remote.fetchCollections()) {
            is Result.Error -> result
            is Result.Success -> {
                dao.replaceFromServer(
                    userId = userId,
                    collections = result.data.map { it.toEntity() },
                    links = result.data.flatMap { it.toLinkEntities() },
                )
                Result.Success(Unit)
            }
        }
    }

    override suspend fun create(name: String): Result<Collection, CollectionError> =
        when (val result = remote.createCollection(name)) {
            is Result.Error -> Result.Error(result.error.toCollectionError())
            is Result.Success -> {
                val entity = result.data.toEntity()
                dao.upsert(entity)
                Result.Success(toCollections(listOf(entity), emptyList()).first())
            }
        }

    override suspend fun rename(id: String, name: String): EmptyResult<CollectionError> =
        when (val result = remote.renameCollection(id, name)) {
            is Result.Error -> Result.Error(result.error.toCollectionError())
            is Result.Success -> {
                dao.rename(id, name, clock.millis())
                Result.Success(Unit)
            }
        }

    override suspend fun delete(id: String): EmptyResult<DataError.Network> {
        val result = remote.deleteCollection(id)
        if (result is Result.Error) return result
        dao.delete(id)
        chatDao.deleteScope(collectionScopeKey(id))
        return Result.Success(Unit)
    }

    override suspend fun addDocuments(
        collectionId: String,
        documentIds: Set<String>,
    ): EmptyResult<DataError.Network> {
        if (documentIds.isEmpty()) return Result.Success(Unit)
        val result = remote.addLinks(documentIds.map { CollectionLinkInsertDto(collectionId, it) })
        if (result is Result.Error) return result
        val now = clock.millis()
        dao.upsertLinks(documentIds.map { CollectionDocumentEntity(collectionId, it, now) })
        dao.touch(listOf(collectionId), now)
        return Result.Success(Unit)
    }

    override suspend fun removeDocument(collectionId: String, documentId: String): EmptyResult<DataError.Network> {
        val result = remote.removeLink(collectionId, documentId)
        if (result is Result.Error) return result
        dao.deleteLink(collectionId, documentId)
        dao.touch(listOf(collectionId), clock.millis())
        return Result.Success(Unit)
    }

    override suspend fun setDocumentCollections(
        documentId: String,
        collectionIds: Set<String>,
    ): EmptyResult<DataError.Network> {
        val current = dao.linksForDocument(documentId).map { it.collectionId }.toSet()
        val change = planMembership(current = current, wanted = collectionIds)
        if (change.isEmpty) return Result.Success(Unit)
        val now = clock.millis()
        if (change.add.isNotEmpty()) {
            val added = remote.addLinks(change.add.map { CollectionLinkInsertDto(it, documentId) })
            if (added is Result.Error) return added
            dao.upsertLinks(change.add.map { CollectionDocumentEntity(it, documentId, now) })
        }
        if (change.remove.isNotEmpty()) {
            val removed = remote.removeDocumentFrom(documentId, change.remove.toList())
            if (removed is Result.Error) {
                // The additions are already saved on the server; keep the cache in step with them.
                dao.touch(change.add.toList(), now)
                return removed
            }
            dao.deleteLinksOfDocument(documentId, change.remove.toList())
        }
        dao.touch((change.add + change.remove).toList(), now)
        return Result.Success(Unit)
    }

    override suspend fun clearLocalData() {
        dao.deleteAll()
    }

    private fun DataError.Network.toCollectionError(): CollectionError =
        if (this == DataError.Network.CONFLICT) {
            CollectionError.Name(CollectionNameError.DUPLICATE)
        } else {
            CollectionError.Data(this)
        }
}
