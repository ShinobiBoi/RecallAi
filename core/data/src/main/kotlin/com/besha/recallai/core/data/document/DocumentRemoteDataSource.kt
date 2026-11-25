package com.besha.recallai.core.data.document

import com.besha.recallai.core.data.network.safeSupabaseCall
import com.besha.recallai.core.domain.util.DataError
import com.besha.recallai.core.domain.util.EmptyResult
import com.besha.recallai.core.domain.util.Result
import com.besha.recallai.core.domain.util.asEmptyResult
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.storage.UploadStatus
import io.github.jan.supabase.storage.storage
import io.github.jan.supabase.storage.uploadAsFlow
import io.ktor.http.ContentType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/** `public.documents` through Postgrest and the private `pdfs` bucket through Storage. RLS scopes both. */
internal class DocumentRemoteDataSource @Inject constructor(
    private val client: SupabaseClient,
) {
    /** The signed-in user's id, or null when signed out. Keeps the id while a token refresh is failing. */
    val userId: Flow<String?> = client.auth.sessionStatus
        .map { status ->
            when (status) {
                is SessionStatus.Authenticated -> status.session.user?.id ?: currentUserId()
                is SessionStatus.RefreshFailure -> currentUserId()
                else -> null
            }
        }
        .distinctUntilChanged()

    fun currentUserId(): String? =
        client.auth.currentUserOrNull()?.id ?: client.auth.currentSessionOrNull()?.user?.id

    suspend fun fetchDocuments(): Result<List<DocumentDto>, DataError.Network> = safeSupabaseCall {
        client.from(TABLE)
            .select { order(column = "created_at", order = Order.DESCENDING) }
            .decodeList<DocumentDto>()
    }

    suspend fun fetchDocument(id: String): Result<DocumentDto?, DataError.Network> = safeSupabaseCall {
        client.from(TABLE)
            .select { filter { eq("id", id) } }
            .decodeSingleOrNull<DocumentDto>()
    }

    /** Idempotent: a retried worker that already created the row does nothing. */
    suspend fun insertDocument(dto: DocumentInsertDto): EmptyResult<DataError.Network> = safeSupabaseCall {
        client.from(TABLE).upsert(dto) {
            onConflict = "id"
            ignoreDuplicates = true
        }
    }.asEmptyResult()

    suspend fun updateStatus(
        id: String,
        status: String,
        progress: Int,
        error: String?,
    ): EmptyResult<DataError.Network> = safeSupabaseCall {
        client.from(TABLE).update({
            set("status", status)
            set("progress", progress)
            set("error", error)
        }) {
            filter { eq("id", id) }
        }
    }.asEmptyResult()

    /** Uploads (or overwrites, on retry) the PDF and reports progress as 0–100. */
    suspend fun uploadPdf(
        storagePath: String,
        bytes: ByteArray,
        onProgress: suspend (Int) -> Unit,
    ): EmptyResult<DataError.Network> = safeSupabaseCall {
        client.storage.from(BUCKET)
            .uploadAsFlow(storagePath, bytes) {
                upsert = true
                contentType = ContentType.Application.Pdf
            }
            .collect { status ->
                if (status is UploadStatus.Progress && status.contentLength > 0) {
                    onProgress((status.totalBytesSend * 100 / status.contentLength).toInt().coerceIn(0, 100))
                }
            }
    }.asEmptyResult()

    private companion object {
        const val TABLE = "documents"
        const val BUCKET = "pdfs"
    }
}
