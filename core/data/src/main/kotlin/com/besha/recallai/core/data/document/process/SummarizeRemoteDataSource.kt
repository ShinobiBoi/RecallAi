package com.besha.recallai.core.data.document.process

import com.besha.recallai.core.data.document.SummaryDto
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
internal data class SummarizeRequestDto(@SerialName("document_id") val documentId: String)

@Serializable
internal data class SummarizeResponseDto(
    val status: String,
    val summary: SummaryDto? = null,
)

/**
 * The `summarize` Edge Function (M4). Generating the summary of a long document can take tens of seconds,
 * so this call gets its own request and socket timeouts instead of the 10 s defaults (supabase-kt's request
 * timeout and OkHttp's read timeout; a read timeout reaches us wrapped as a "no internet" error).
 * Error statuses: 400 don't retry, 404 document gone, 409 not summarizing, 503 retryable.
 */
internal class SummarizeRemoteDataSource @Inject constructor(
    private val client: SupabaseClient,
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun summarize(documentId: String): Result<SummarizeResponseDto, DataError.Network> = safeSupabaseCall {
        val body = json.encodeToString(SummarizeRequestDto.serializer(), SummarizeRequestDto(documentId))
        val response = client.functions.invoke(function = FUNCTION) {
            contentType(ContentType.Application.Json)
            setBody(body)
            timeout {
                requestTimeoutMillis = TIMEOUT_MILLIS
                // OkHttp's own 10 s read timeout applies unless the socket timeout is raised too.
                socketTimeoutMillis = TIMEOUT_MILLIS
            }
        }
        json.decodeFromString(SummarizeResponseDto.serializer(), response.bodyAsText())
    }

    private companion object {
        const val FUNCTION = "summarize"
        const val TIMEOUT_MILLIS = 90_000L
    }
}
