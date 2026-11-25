package com.besha.recallai.feature.library.presentation

import com.besha.recallai.core.designsystem.util.UiText
import com.besha.recallai.core.domain.util.PdfImportError
import com.besha.recallai.core.domain.util.PdfLimits
import com.besha.recallai.feature.library.R
import com.besha.recallai.core.designsystem.R as DesignSystemR

internal fun PdfImportError.toUiText(): UiText = when (this) {
    PdfImportError.NOT_A_PDF -> UiText.StringResource(R.string.import_error_not_pdf)
    PdfImportError.UNREADABLE -> UiText.StringResource(R.string.import_error_unreadable)
    PdfImportError.NO_PAGES -> UiText.StringResource(R.string.import_error_no_pages)
    PdfImportError.TOO_LARGE -> UiText.StringResource(
        R.string.import_error_too_large,
        arrayOf(PdfLimits.MAX_BYTES / (1024 * 1024)),
    )
    PdfImportError.TOO_MANY_PAGES -> UiText.StringResource(
        R.string.import_error_too_many_pages,
        arrayOf(PdfLimits.MAX_PAGES),
    )
    PdfImportError.DISK_FULL -> UiText.StringResource(DesignSystemR.string.error_disk_full)
}
