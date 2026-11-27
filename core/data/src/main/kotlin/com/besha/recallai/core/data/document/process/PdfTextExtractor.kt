package com.besha.recallai.core.data.document.process

import android.content.Context
import com.besha.recallai.core.domain.util.AppDispatchers
import com.besha.recallai.core.domain.util.Dispatcher
import com.besha.recallai.core.domain.util.Error
import com.besha.recallai.core.domain.util.Result
import com.besha.recallai.core.model.DocumentError
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.text.PDFTextStripper
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

/** Why extraction failed, as the [DocumentError] the document is marked with. */
internal data class ExtractError(val reason: DocumentError) : Error

/** Per-page text from a local PDF with PdfBox-Android (PLAN §6). */
internal class PdfTextExtractor @Inject constructor(
    @param:ApplicationContext private val context: Context,
    @param:Dispatcher(AppDispatchers.IO) private val ioDispatcher: CoroutineDispatcher,
) {
    /**
     * Text of every page, in order (index 0 = page 1). [onPage] gets (pagesDone, totalPages) after each page.
     * Fails with [DocumentError.PDF_LOCKED], [DocumentError.EXTRACT_FAILED] or [DocumentError.NO_TEXT].
     */
    suspend fun extract(
        file: File,
        onPage: suspend (done: Int, total: Int) -> Unit,
    ): Result<List<String>, ExtractError> = withContext(ioDispatcher) {
        PDFBoxResourceLoader.init(context) // idempotent
        try {
            // Temp-file buffering keeps big PDFs out of the heap.
            PDDocument.load(file, MemoryUsageSetting.setupTempFileOnly()).use { document ->
                val total = document.numberOfPages
                val stripper = PDFTextStripper()
                val pages = ArrayList<String>(total)
                for (page in 1..total) {
                    ensureActive()
                    stripper.startPage = page
                    stripper.endPage = page
                    pages += stripper.getText(document).orEmpty()
                    onPage(page, total)
                }
                if (pages.none(::hasText)) Result.Error(ExtractError(DocumentError.NO_TEXT)) else Result.Success(pages)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: InvalidPasswordException) {
            Result.Error(ExtractError(DocumentError.PDF_LOCKED))
        } catch (e: Exception) {
            Result.Error(ExtractError(DocumentError.EXTRACT_FAILED))
        } catch (e: OutOfMemoryError) {
            Result.Error(ExtractError(DocumentError.EXTRACT_FAILED))
        }
    }

    private fun hasText(page: String): Boolean = page.any { it.isLetterOrDigit() }
}
