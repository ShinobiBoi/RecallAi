package com.besha.recallai.core.data.collection

import com.besha.recallai.core.data.network.safeSupabaseCall
import com.besha.recallai.core.domain.util.DataError
import com.besha.recallai.core.domain.util.EmptyResult
import com.besha.recallai.core.domain.util.Result
import com.besha.recallai.core.domain.util.asEmptyResult
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import javax.inject.Inject

/** A `collections` row with its links embedded (Postgrest resource embedding). */
@Serializable
internal data class CollectionDto(
    val id: String,
    @SerialName("user_id") val userId: String,
    val name: String,
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("updated_at") val updatedAt: String = "",
    @SerialName("collection_documents") val documents: List<CollectionLinkDto> = emptyList(),
)

@Serializable
internal data class CollectionLinkDto(
    @SerialName("document_id") val documentId: String,
    @SerialName("added_at") val addedAt: String = "",
)

@Serializable
internal data class CollectionInsertDto(val name: String)

@Serializable
internal data class CollectionLinkInsertDto(
    @SerialName("collection_id") val collectionId: String,
    @SerialName("document_id") val documentId: String,
)

/**
 * `collections` / `collection_documents` through Postgrest (M7). RLS limits both to the user's rows, and the
 * link policies also check that the collection and the document are the user's. user_id defaults to auth.uid().
 * A duplicate name comes back as HTTP 409 (unique index), i.e. [DataError.Network.CONFLICT].
 */
internal class CollectionRemoteDataSource @Inject constructor(
    private val client: SupabaseClient,
) {
    suspend fun fetchCollections(): Result<List<CollectionDto>, DataError.Network> = safeSupabaseCall {
        client.from(COLLECTIONS)
            .select(Columns.raw(COLUMNS)) { order(column = "updated_at", order = Order.DESCENDING) }
            .decodeList<CollectionDto>()
    }

    suspend fun createCollection(name: String): Result<CollectionDto, DataError.Network> = safeSupabaseCall {
        client.from(COLLECTIONS)
            .insert(CollectionInsertDto(name)) { select(Columns.raw(COLUMNS)) }
            .decodeSingle<CollectionDto>()
    }

    suspend fun renameCollection(id: String, name: String): EmptyResult<DataError.Network> = safeSupabaseCall {
        client.from(COLLECTIONS).update({ set("name", name) }) { filter { eq("id", id) } }
    }.asEmptyResult()

    /** Links and the collection's Ask thread go with it (on delete cascade). */
    suspend fun deleteCollection(id: String): EmptyResult<DataError.Network> = safeSupabaseCall {
        client.from(COLLECTIONS).delete { filter { eq("id", id) } }
    }.asEmptyResult()

    /** Already-linked documents are ignored (upsert on the primary key, no update). */
    suspend fun addLinks(links: List<CollectionLinkInsertDto>): EmptyResult<DataError.Network> = safeSupabaseCall {
        client.from(LINKS).upsert(links) {
            onConflict = "collection_id,document_id"
            ignoreDuplicates = true
        }
    }.asEmptyResult()

    suspend fun removeLink(collectionId: String, documentId: String): EmptyResult<DataError.Network> =
        safeSupabaseCall {
            client.from(LINKS).delete {
                filter {
                    eq("collection_id", collectionId)
                    eq("document_id", documentId)
                }
            }
        }.asEmptyResult()

    suspend fun removeDocumentFrom(documentId: String, collectionIds: List<String>): EmptyResult<DataError.Network> =
        safeSupabaseCall {
            client.from(LINKS).delete {
                filter {
                    eq("document_id", documentId)
                    isIn("collection_id", collectionIds)
                }
            }
        }.asEmptyResult()

    private companion object {
        const val COLLECTIONS = "collections"
        const val LINKS = "collection_documents"
        const val COLUMNS = "id, user_id, name, created_at, updated_at, collection_documents(document_id, added_at)"
    }
}
