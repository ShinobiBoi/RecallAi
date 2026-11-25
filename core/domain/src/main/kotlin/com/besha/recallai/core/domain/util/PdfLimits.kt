package com.besha.recallai.core.domain.util

/** MVP upload limits (PLAN §1). The `pdfs` bucket enforces the same byte limit on the server. */
object PdfLimits {
    const val MAX_BYTES: Long = 20L * 1024 * 1024
    const val MAX_PAGES: Int = 300
}
