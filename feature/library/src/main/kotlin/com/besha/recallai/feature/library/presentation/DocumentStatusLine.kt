package com.besha.recallai.feature.library.presentation

import com.besha.recallai.core.designsystem.util.UiText
import com.besha.recallai.core.designsystem.util.toShortUiText
import com.besha.recallai.core.model.Document
import com.besha.recallai.core.model.DocumentError
import com.besha.recallai.core.model.DocumentStatus
import com.besha.recallai.feature.library.R

/**
 * The row's stage line (LibraryProcessing.html): what is happening now, or why it failed.
 * Null for Ready documents, which show "pages · time" instead.
 */
internal fun Document.statusLine(): UiText? = when (status) {
    DocumentStatus.UPLOADING -> UiText.StringResource(R.string.row_uploading, arrayOf(progress))
    DocumentStatus.EXTRACTING -> {
        val pages = pageCount
        if (pages != null && pages > 0) {
            // progress = pages done * 100 / total, so this is the page being read (1-based).
            val page = (progress * pages / 100 + 1).coerceIn(1, pages)
            UiText.StringResource(R.string.row_extracting_page, arrayOf(page, pages))
        } else {
            UiText.StringResource(R.string.row_extracting)
        }
    }
    DocumentStatus.EMBEDDING -> UiText.StringResource(R.string.row_embedding, arrayOf(progress))
    DocumentStatus.SUMMARIZING -> UiText.StringResource(R.string.row_summarizing)
    DocumentStatus.FAILED -> (error ?: DocumentError.UNKNOWN).toShortUiText()
    DocumentStatus.READY -> null
}
