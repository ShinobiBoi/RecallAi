package com.besha.recallai.core.domain.util

/** Why a picked file can't be added to the library. */
enum class PdfImportError : Error {
    /** The file isn't a PDF (or the picker returned something we can't read). */
    NOT_A_PDF,

    /** Corrupt or password-protected. */
    UNREADABLE,
    NO_PAGES,
    TOO_LARGE,
    TOO_MANY_PAGES,
    DISK_FULL,
}
