package com.besha.recallai.core.data.document.process

import com.besha.recallai.core.data.network.safeSupabaseCall
import com.besha.recallai.core.domain.util.DataError
import com.besha.recallai.core.domain.util.Result
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.functions.functions
import io.ktor.client.statement.bodyAsText
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import javax.inject.Inject

@Serializable
internal data class IngestPageDto(val page: Int, val text: String)

@Serializable
internal data class IngestRequestDto(
    @SerialName("document_id") val documentId: String,
    val pages: List<IngestPageDto>,
    @SerialName("first_page") val firstPage: Int,
    @SerialName("last_page") val lastPage: Int,
    @SerialName("total_pages") val totalPages: Int,
)

@Serializable
internal data class IngestResponseDto(
    val status: String,
    val progress: Int,
    @SerialName("processed_pages") val processedPages: Int,
)

/**
 * The `ingest` Edge Function (chunk + embed + store one batch of pages). Called with the user's JWT.
 * Error statuses: 400 bad request, 404 document gone, 409 not processing, 503 retryable.
 */
internal class IngestRemoteDataSource @Inject constructor(
    private val client: SupabaseClient,
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun ingest(request: IngestRequestDto): Result<IngestResponseDto, DataError.Network> = safeSupabaseCall {
        val response = client.functions.invoke(function = FUNCTION, body = request)
        json.decodeFromString<IngestResponseDto>(response.bodyAsText())
    }

    private companion object {
        const val FUNCTION = "ingest"
    }
}
