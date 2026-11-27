package com.besha.recallai.core.data.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Local mirror of a `documents` row. [status] holds the server's lower-case status string. */
@Entity(
    tableName = "documents",
    indices = [Index(value = ["userId", "createdAtMillis"])],
)
internal data class DocumentEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val title: String,
    val fileName: String,
    val storagePath: String,
    val sizeBytes: Long,
    val pageCount: Int?,
    val status: String,
    val progress: Int,
    val error: String?,
    val createdAtMillis: Long,
    /** True until the upload worker has created the server row; refresh never deletes these. */
    val isLocalOnly: Boolean,
    /** Pages the server has chunked + embedded (added in schema v2). */
    @ColumnInfo(defaultValue = "0") val processedPages: Int = 0,
    /** `documents.summary` as JSON ([com.besha.recallai.core.data.document.SummaryDto]), schema v3. */
    val summaryJson: String? = null,
    /** `summary_failed` when the summary step gave up on a Ready document (v3). */
    val summaryError: String? = null,
    /** Stored chunks on the server (v3). */
    @ColumnInfo(defaultValue = "0") val chunkCount: Int = 0,
)
