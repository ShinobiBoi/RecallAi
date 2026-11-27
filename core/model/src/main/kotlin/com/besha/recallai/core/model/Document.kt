package com.besha.recallai.core.model

/** A PDF in the user's library. [createdAtMillis] is epoch millis (UTC). */
data class Document(
    val id: String,
    val title: String,
    val fileName: String,
    val sizeBytes: Long,
    val pageCount: Int?,
    val status: DocumentStatus,
    /** 0–100 for the current stage (upload progress while [DocumentStatus.UPLOADING]). */
    val progress: Int,
    val createdAtMillis: Long,
    /** Why processing stopped; set only while [status] is [DocumentStatus.FAILED]. */
    val error: DocumentError? = null,
    /** Pages already chunked and embedded by the server (the resume point for processing). */
    val processedPages: Int = 0,
    /** The AI summary; null until the summary step has run (or when it failed, see [summaryFailed]). */
    val summary: DocumentSummary? = null,
    /** The summary step gave up on this (still Ready) document; "Try again" requests a new one. */
    val summaryFailed: Boolean = false,
    /** Stored passages ("Passages indexed"). */
    val chunkCount: Int = 0,
)

/** Pipeline stages, in order. Matches the `documents.status` check constraint in Supabase. */
enum class DocumentStatus {
    UPLOADING,
    EXTRACTING,
    EMBEDDING,
    SUMMARIZING,
    READY,
    FAILED;

    val isInProgress: Boolean get() = this != READY && this != FAILED
}

/** A picked PDF copied into app storage and inspected, but not uploaded yet. */
data class StagedPdf(
    val id: String,
    val fileName: String,
    val sizeBytes: Long,
    val pageCount: Int,
)
