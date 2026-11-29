package com.besha.recallai.core.data.chat

import com.besha.recallai.core.data.BuildConfig
import com.besha.recallai.core.data.log.DataLog
import com.besha.recallai.core.data.network.toNetworkError
import com.besha.recallai.core.domain.util.DataError
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.timeout
import io.ktor.client.request.header
import io.ktor.client.request.preparePost
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.utils.io.readUTF8Line
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

/** Thrown by [ChatStreamDataSource.stream] for failures before or during the stream. */
internal class ChatStreamException(val error: DataError.Network, cause: Throwable? = null) : Exception(cause)

/**
 * The `chat` Edge Function's SSE stream (M6). supabase-kt's Functions client reads whole responses, so this
 * is a plain Ktor call with the user's access token (PLAN §8 "SSE through supabase-kt"). The socket timeout
 * is the longest silence allowed between events, not a limit on the whole answer.
 */
@Singleton
internal class ChatStreamDataSource @Inject constructor(
    private val supabase: SupabaseClient,
) {
    private val json = Json { ignoreUnknownKeys = true }

    private val httpClient = HttpClient(OkHttp) {
        install(HttpTimeout) {
            connectTimeoutMillis = 15_000
            socketTimeoutMillis = SILENCE_TIMEOUT_MILLIS
            requestTimeoutMillis = WHOLE_ANSWER_TIMEOUT_MILLIS
        }
        expectSuccess = false
    }

    /** Raw events, in order. Throws [ChatStreamException] on HTTP and network errors. */
    fun stream(question: String, documentId: String?, collectionId: String?): Flow<SseEvent> = flow {
        val body = json.encodeToString(
            ChatRequestDto.serializer(),
            ChatRequestDto(question, documentId, collectionId),
        )
        var refreshed = false
        while (true) {
            val token = supabase.auth.currentAccessTokenOrNull()
                ?: throw ChatStreamException(DataError.Network.UNAUTHORIZED)
            var unauthorized = false
            try {
                httpClient.preparePost(URL) {
                    header(HttpHeaders.Authorization, "Bearer $token")
                    header("apikey", BuildConfig.SUPABASE_PUBLISHABLE_KEY)
                    header(HttpHeaders.Accept, "text/event-stream")
                    contentType(ContentType.Application.Json)
                    setBody(body)
                    timeout { socketTimeoutMillis = SILENCE_TIMEOUT_MILLIS }
                }.execute { response ->
                    if (response.status == HttpStatusCode.Unauthorized && !refreshed) {
                        unauthorized = true
                        return@execute
                    }
                    if (!response.status.isSuccess()) {
                        DataLog.w(DataLog.NET, "chat failed with HTTP ${response.status.value}")
                        throw ChatStreamException(response.status.value.toNetworkError())
                    }
                    val channel = response.bodyAsChannel()
                    val parser = SseParser()
                    while (true) {
                        val line = channel.readUTF8Line() ?: break
                        parser.feed(line)?.let { emit(it) }
                    }
                    parser.finish()?.let { emit(it) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: ChatStreamException) {
                throw e
            } catch (e: Exception) {
                DataLog.w(DataLog.NET, "chat stream broke: ${e::class.simpleName}: ${e.message}", e)
                throw ChatStreamException(e.toNetworkError(), e)
            }
            if (!unauthorized) return@flow
            // The access token expired between auto-refreshes: refresh once and send again.
            refreshed = true
            runCatching { supabase.auth.refreshCurrentSession() }
                .onFailure { throw ChatStreamException(DataError.Network.UNAUTHORIZED, it) }
        }
    }

    private companion object {
        val URL = "${BuildConfig.SUPABASE_URL.trimEnd('/')}/functions/v1/chat"
        const val SILENCE_TIMEOUT_MILLIS = 90_000L
        const val WHOLE_ANSWER_TIMEOUT_MILLIS = 180_000L
    }
}
