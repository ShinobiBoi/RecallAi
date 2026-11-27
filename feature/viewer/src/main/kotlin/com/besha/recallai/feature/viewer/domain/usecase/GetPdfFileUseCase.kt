package com.besha.recallai.feature.viewer.domain.usecase

import com.besha.recallai.core.domain.repository.PdfRepository
import com.besha.recallai.core.domain.util.DataError
import com.besha.recallai.core.domain.util.Result
import javax.inject.Inject

/** Path of a local copy of the PDF; downloads it first when this device has none. */
internal class GetPdfFileUseCase @Inject constructor(
    private val pdfRepository: PdfRepository,
) {
    suspend operator fun invoke(documentId: String): Result<String, DataError> = pdfRepository.getPdfFile(documentId)
}
