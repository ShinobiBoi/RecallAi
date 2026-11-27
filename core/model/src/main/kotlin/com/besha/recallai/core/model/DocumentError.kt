package com.besha.recallai.core.model

/** Why a document failed. Stored on the server as a lower-case code; unknown codes map to [UNKNOWN]. */
enum class DocumentError {
    /** No text layer at all: a scanned or image-only PDF (OCR is out of scope). */
    NO_TEXT,

    /** Password-protected, so PdfBox can't read it. */
    PDF_LOCKED,

    /** Corrupt or unreadable while extracting text. */
    EXTRACT_FAILED,

    /** The ingest function kept failing (Gemini or the database). */
    EMBED_FAILED,

    /** The upload kept failing. */
    UPLOAD_FAILED,

    /** Neither the local copy nor the Storage file exists any more. */
    FILE_MISSING,

    UNKNOWN,
}
