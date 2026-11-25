package com.besha.recallai.core.data.document

import com.besha.recallai.core.data.database.DocumentEntity
import com.besha.recallai.core.model.Document
import com.besha.recallai.core.model.DocumentStatus
import java.time.OffsetDateTime

/** The lower-case string stored in Supabase and Room. */
internal val DocumentStatus.wireName: String get() = name.lowercase()

/** Unknown values (e.g. a status added on the server later) show as failed instead of crashing. */
internal fun String.toDocumentStatus(): DocumentStatus =
    DocumentStatus.entries.firstOrNull { it.wireName == trim().lowercase() } ?: DocumentStatus.FAILED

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

internal fun DocumentEntity.toDocument(): Document = Document(
    id = id,
    title = title,
    fileName = fileName,
    sizeBytes = sizeBytes,
    pageCount = pageCount,
    status = status.toDocumentStatus(),
    progress = progress.coerceIn(0, 100),
    createdAtMillis = createdAtMillis,
)
