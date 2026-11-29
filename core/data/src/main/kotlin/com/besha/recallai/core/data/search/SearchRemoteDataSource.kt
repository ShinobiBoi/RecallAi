package com.besha.recallai.core.data.search

import com.besha.recallai.core.data.network.safeSupabaseCall
import com.besha.recallai.core.domain.util.DataError
import com.besha.recallai.core.domain.util.Result
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.functions.functions
import io.ktor.client.plugins.timeout
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import javax.inject.Inject

@Serializable
internal data class SearchRequestDto(
    val query: String,
    @SerialName("collection_id") val collectionId: String? = null,
)

@Serializable
internal data class SearchResponseDto(val results: List<SearchResultDto> = emptyList())

@Serializable
internal data class SearchResultDto(
    @SerialName("chunk_id") val chunkId: String,
    @SerialName("document_id") val documentId: String,
    val title: String,
    val page: Int,
    val content: String,
    val similarity: Double,
)

/**
 * The `search` Edge Function (M5): embeds the query on the server and returns matching passages.
 * Embedding + vector search usually take 1–3 s; the timeouts leave room for a cold start.
 * Error statuses: 400 bad query, 401 signed out, 503 retryable.
 */
internal class SearchRemoteDataSource @Inject constructor(
    private val client: SupabaseClient,
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun search(query: String, collectionId: String?): Result<SearchResponseDto, DataError.Network> = safeSupabaseCall {
        val body = json.encodeToString(SearchRequestDto.serializer(), SearchRequestDto(query, collectionId))
        val response = client.functions.invoke(function = FUNCTION) {
            contentType(ContentType.Application.Json)
            setBody(body)
            timeout {
                requestTimeoutMillis = TIMEOUT_MILLIS
                socketTimeoutMillis = TIMEOUT_MILLIS
            }
        }
        json.decodeFromString(SearchResponseDto.serializer(), response.bodyAsText())
    }

    private companion object {
        const val FUNCTION = "search"
        const val TIMEOUT_MILLIS = 30_000L
    }
}
