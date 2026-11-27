package com.besha.recallai.core.data.document

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** A `public.documents` row as Postgrest returns it. */
@Serializable
internal data class DocumentDto(
    val id: String,
    @SerialName("user_id") val userId: String,
    val title: String,
    @SerialName("file_name") val fileName: String,
    @SerialName("storage_path") val storagePath: String,
    @SerialName("size_bytes") val sizeBytes: Long,
    @SerialName("page_count") val pageCount: Int? = null,
    val status: String,
    val progress: Int = 0,
    val error: String? = null,
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("processed_pages") val processedPages: Int = 0,
    val summary: SummaryDto? = null,
    @SerialName("summary_error") val summaryError: String? = null,
    @SerialName("chunk_count") val chunkCount: Int = 0,
)

/** `documents.summary` (jsonb), written by the `summarize` function. Also the Room column's JSON. */
@Serializable
internal data class SummaryDto(
    val text: String,
    @SerialName("key_points") val keyPoints: List<KeyPointDto> = emptyList(),
)

@Serializable
internal data class KeyPointDto(
    val text: String,
    val page: Int,
)

/** Columns the app sets when it creates the row; the server fills the rest. */
@Serializable
internal data class DocumentInsertDto(
    val id: String,
    @SerialName("user_id") val userId: String,
    val title: String,
    @SerialName("file_name") val fileName: String,
    @SerialName("storage_path") val storagePath: String,
    @SerialName("size_bytes") val sizeBytes: Long,
    @SerialName("page_count") val pageCount: Int?,
    val status: String,
)
