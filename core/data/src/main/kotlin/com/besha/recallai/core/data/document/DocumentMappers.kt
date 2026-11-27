package com.besha.recallai.core.data.document

import com.besha.recallai.core.data.database.DocumentEntity
import com.besha.recallai.core.data.log.DataLog
import com.besha.recallai.core.model.Document
import com.besha.recallai.core.model.DocumentError
import com.besha.recallai.core.model.DocumentStatus
import com.besha.recallai.core.model.DocumentSummary
import com.besha.recallai.core.model.KeyPoint
import kotlinx.serialization.json.Json
import java.time.OffsetDateTime

/** The Room column stores the server's summary JSON as is; unknown keys from a newer server are ignored. */
private val summaryJson = Json { ignoreUnknownKeys = true }

/** The code stored in `documents.summary_error` when the summary step gives up. */
internal const val SUMMARY_FAILED = "summary_failed"

internal fun SummaryDto.toJson(): String = summaryJson.encodeToString(SummaryDto.serializer(), this)

/** A malformed or empty summary maps to null (and is logged), never a crash. */
internal fun String?.toDocumentSummary(): DocumentSummary? {
    if (this.isNullOrBlank()) return null
    val dto = try {
        summaryJson.decodeFromString(SummaryDto.serializer(), this)
    } catch (e: Exception) {
        DataLog.w(DataLog.SYNC, "unreadable summary JSON, ignoring it", e)
        return null
    }
    val points = dto.keyPoints.filter { it.text.isNotBlank() && it.page >= 1 }.map { KeyPoint(it.text.trim(), it.page) }
    if (dto.text.isBlank()) return null
    return DocumentSummary(text = dto.text.trim(), keyPoints = points)
}

/** The lower-case string stored in Supabase and Room. */
internal val DocumentStatus.wireName: String get() = name.lowercase()

/** Unknown values (e.g. a status added on the server later) show as failed instead of crashing. */
internal fun String.toDocumentStatus(): DocumentStatus =
    DocumentStatus.entries.firstOrNull { it.wireName == trim().lowercase() } ?: DocumentStatus.FAILED

/** The lower-case error code stored in Supabase and Room (e.g. `no_text`). */
internal val DocumentError.wireName: String get() = name.lowercase()

/** Unknown or blank codes map to [DocumentError.UNKNOWN]; null stays null. */
internal fun String?.toDocumentError(): DocumentError? {
    val code = this?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: return null
    return DocumentError.entries.firstOrNull { it.wireName == code } ?: DocumentError.UNKNOWN
}

/** Postgres `timestamptz` (ISO-8601 with offset) → epoch millis; 0 when it can't be parsed. */
internal fun parseTimestampMillis(value: String): Long =
    runCatching { OffsetDateTime.parse(value).toInstant().toEpochMilli() }.getOrDefault(0L)

/** "Lecture 3.PDF" → "Lecture 3". Blank names fall back to [fallback]. */
internal fun titleFromFileName(fileName: String, fallback: String = "Untitled"): String {
    val trimmed = fileName.trim()
    val withoutExtension = if (trimmed.endsWith(".pdf", ignoreCase = true)) trimmed.dropLast(4) else trimmed
    return withoutExtension.trim().ifBlank { fallback }
}

internal fun DocumentDto.toEntity(): DocumentEntity = DocumentEntity(
    id = id,
    userId = userId,
    title = title,
    fileName = fileName,
    storagePath = storagePath,
    sizeBytes = sizeBytes,
    pageCount = pageCount,
    status = status.toDocumentStatus().wireName,
    progress = progress.coerceIn(0, 100),
    error = error,
    createdAtMillis = parseTimestampMillis(createdAt),
    isLocalOnly = false,
    processedPages = processedPages.coerceAtLeast(0),
    summaryJson = summary?.toJson(),
    summaryError = summaryError,
    chunkCount = chunkCount.coerceAtLeast(0),
)

internal fun DocumentEntity.toInsertDto(): DocumentInsertDto = DocumentInsertDto(
    id = id,
    userId = userId,
    title = title,
    fileName = fileName,
    storagePath = storagePath,
    sizeBytes = sizeBytes,
    pageCount = pageCount,
    status = DocumentStatus.UPLOADING.wireName,
)

internal fun DocumentEntity.toDocument(): Document {
    val documentStatus = status.toDocumentStatus()
    val summary = summaryJson.toDocumentSummary()
    return Document(
        id = id,
        title = title,
        fileName = fileName,
        sizeBytes = sizeBytes,
        pageCount = pageCount,
        status = documentStatus,
        progress = progress.coerceIn(0, 100),
        createdAtMillis = createdAtMillis,
        // A leftover error on a document that is processing again is not shown.
        error = if (documentStatus == DocumentStatus.FAILED) error.toDocumentError() ?: DocumentError.UNKNOWN else null,
        processedPages = processedPages,
        summary = summary,
        // Only a Ready document without a summary shows the failure; a new request clears it.
        summaryFailed = documentStatus == DocumentStatus.READY && summaryError != null && summary == null,
        chunkCount = chunkCount,
    )
}
