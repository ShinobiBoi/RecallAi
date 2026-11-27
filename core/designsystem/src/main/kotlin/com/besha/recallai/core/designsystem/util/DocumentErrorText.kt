package com.besha.recallai.core.designsystem.util

import com.besha.recallai.core.designsystem.R
import com.besha.recallai.core.model.DocumentError

/** Heading for the Failed state (Detail). */
fun DocumentError.toTitleUiText(): UiText = UiText.StringResource(
    when (this) {
        DocumentError.NO_TEXT -> R.string.doc_error_no_text_title
        DocumentError.PDF_LOCKED -> R.string.doc_error_locked_title
        DocumentError.EXTRACT_FAILED -> R.string.doc_error_extract_title
        DocumentError.EMBED_FAILED -> R.string.doc_error_embed_title
        DocumentError.UPLOAD_FAILED -> R.string.doc_error_upload_title
        DocumentError.FILE_MISSING -> R.string.doc_error_missing_title
        DocumentError.UNKNOWN -> R.string.doc_error_unknown_title
    },
)

/** One or two sentences explaining what happened (Detail). */
fun DocumentError.toMessageUiText(): UiText = UiText.StringResource(
    when (this) {
        DocumentError.NO_TEXT -> R.string.doc_error_no_text_message
        DocumentError.PDF_LOCKED -> R.string.doc_error_locked_message
        DocumentError.EXTRACT_FAILED -> R.string.doc_error_extract_message
        DocumentError.EMBED_FAILED -> R.string.doc_error_embed_message
        DocumentError.UPLOAD_FAILED -> R.string.doc_error_upload_message
        DocumentError.FILE_MISSING -> R.string.doc_error_missing_message
        DocumentError.UNKNOWN -> R.string.doc_error_unknown_message
    },
)

/** A few words for a list row (Library "Needs attention"). */
fun DocumentError.toShortUiText(): UiText = UiText.StringResource(
    when (this) {
        DocumentError.NO_TEXT -> R.string.doc_error_no_text_short
        DocumentError.PDF_LOCKED -> R.string.doc_error_locked_short
        DocumentError.EXTRACT_FAILED -> R.string.doc_error_extract_short
        DocumentError.EMBED_FAILED -> R.string.doc_error_embed_short
        DocumentError.UPLOAD_FAILED -> R.string.doc_error_upload_short
        DocumentError.FILE_MISSING -> R.string.doc_error_missing_short
        DocumentError.UNKNOWN -> R.string.doc_error_unknown_short
    },
)
