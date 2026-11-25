package com.besha.recallai.feature.library.domain.usecase

import com.besha.recallai.core.domain.repository.DocumentRepository
import com.besha.recallai.core.domain.util.DataError
import com.besha.recallai.core.domain.util.EmptyResult
import com.besha.recallai.core.domain.util.PdfImportError
import com.besha.recallai.core.domain.util.PdfLimits
import com.besha.recallai.core.domain.util.Result
import javax.inject.Inject

/**
 * Stage the picked PDF → check the MVP limits → add it to the library and schedule the upload.
 * The staged copy is deleted on every failure after staging.
 */
class UploadPdfUseCase @Inject constructor(
    private val documentRepository: DocumentRepository,
) {
    suspend operator fun invoke(uri: String): EmptyResult<PdfImportError> {
        val staged = when (val result = documentRepository.stagePdf(uri, PdfLimits.MAX_BYTES)) {
            is Result.Error -> return result
            is Result.Success -> result.data
        }
        val limitError = when {
            staged.sizeBytes > PdfLimits.MAX_BYTES -> PdfImportError.TOO_LARGE
            staged.pageCount <= 0 -> PdfImportError.NO_PAGES
            staged.pageCount > PdfLimits.MAX_PAGES -> PdfImportError.TOO_MANY_PAGES
            else -> null
        }
        if (limitError != null) {
            documentRepository.discardStaged(staged)
            return Result.Error(limitError)
        }
        return when (val started = documentRepository.startUpload(staged)) {
            is Result.Success -> Result.Success(Unit)
            is Result.Error -> {
                documentRepository.discardStaged(staged)
                Result.Error(
                    if (started.error == DataError.Local.DISK_FULL) PdfImportError.DISK_FULL
                    else PdfImportError.UNREADABLE,
                )
            }
        }
    }
}
