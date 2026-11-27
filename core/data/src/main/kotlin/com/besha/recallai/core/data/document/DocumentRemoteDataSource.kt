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
import io.github.jan.supabase.postgrest.query.filter.FilterOperator
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.decodeRecord
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import io.github.jan.supabase.storage.UploadStatus
import io.github.jan.supabase.storage.storage
import io.github.jan.supabase.storage.uploadAsFlow
import io.ktor.http.ContentType
import com.besha.recallai.core.model.DocumentStatus
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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

    /** Back to the start of processing (Retry): extracting, nothing processed, no error. */
    suspend fun resetForProcessing(id: String): EmptyResult<DataError.Network> = safeSupabaseCall {
        client.from(TABLE).update({
            set("status", DocumentStatus.EXTRACTING.wireName)
            set("progress", 0)
            set("processed_pages", 0)
            set("error", null as String?)
        }) {
            filter { eq("id", id) }
        }
    }.asEmptyResult()

    /** Progress only (extraction runs on the device). */
    suspend fun updateProgress(id: String, progress: Int): EmptyResult<DataError.Network> = safeSupabaseCall {
        client.from(TABLE).update({ set("progress", progress) }) {
            filter { eq("id", id) }
        }
    }.asEmptyResult()

    /** Removes a document's chunks so a retry starts clean. */
    suspend fun deleteChunks(documentId: String): EmptyResult<DataError.Network> = safeSupabaseCall {
        client.from(CHUNKS_TABLE).delete { filter { eq("document_id", documentId) } }
    }.asEmptyResult()

    /** "Generate summary": a Ready document goes back to `summarizing`, with no leftover failure. */
    suspend fun requestSummary(id: String): EmptyResult<DataError.Network> = safeSupabaseCall {
        client.from(TABLE).update({
            set("status", DocumentStatus.SUMMARIZING.wireName)
            set("progress", 100)
            set("summary_error", null as String?)
        }) {
            filter {
                eq("id", id)
                eq("status", DocumentStatus.READY.wireName)
            }
        }
    }.asEmptyResult()

    /** The summary step gave up: the document is Ready anyway (search and chat work) with a summary error. */
    suspend fun markSummaryFailed(id: String): EmptyResult<DataError.Network> = safeSupabaseCall {
        client.from(TABLE).update({
            set("status", DocumentStatus.READY.wireName)
            set("progress", 100)
            set("summary_error", SUMMARY_FAILED)
        }) {
            filter {
                eq("id", id)
                eq("status", DocumentStatus.SUMMARIZING.wireName)
            }
        }
    }.asEmptyResult()

    /** Removes the PDF from Storage. Removing a file that is already gone succeeds. */
    suspend fun deletePdf(storagePath: String): EmptyResult<DataError.Network> = safeSupabaseCall {
        client.storage.from(BUCKET).delete(storagePath)
    }.asEmptyResult()

    /** Deletes the row; its chunks go with it (`on delete cascade`). */
    suspend fun deleteDocument(id: String): EmptyResult<DataError.Network> = safeSupabaseCall {
        client.from(TABLE).delete { filter { eq("id", id) } }
    }.asEmptyResult()

    /** The stored PDF, for re-processing when the local copy is gone. */
    suspend fun downloadPdf(storagePath: String): Result<ByteArray, DataError.Network> = safeSupabaseCall {
        client.storage.from(BUCKET).downloadAuthenticated(storagePath)
    }

    /**
     * The user's `documents` changes over Realtime. Updates carry the row; inserts and deletes come as
     * [DocumentChange.Other] (the caller refreshes). Fails if the channel can't subscribe.
     */
    fun documentChanges(userId: String): Flow<DocumentChange> = channelFlow {
        val channel = client.channel("documents-$userId-${System.nanoTime()}")
        val changes = channel.postgresChangeFlow<PostgresAction>(schema = "public") {
            table = TABLE
            filter("user_id", FilterOperator.EQ, userId)
        }
        // Collect before subscribing, so no event between the two is missed.
        launch {
            changes.collect { action ->
                send(
                    when (action) {
                        is PostgresAction.Update -> DocumentChange.Updated(action.decodeRecord<DocumentDto>())
                        else -> DocumentChange.Other
                    },
                )
            }
        }
        try {
            channel.subscribe(blockUntilSubscribed = true)
            awaitCancellation()
        } finally {
            withContext(NonCancellable) { runCatching { client.realtime.removeChannel(channel) } }
        }
    }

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
        const val CHUNKS_TABLE = "chunks"
    }
}
