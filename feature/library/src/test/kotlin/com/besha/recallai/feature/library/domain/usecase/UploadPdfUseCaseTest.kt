package com.besha.recallai.feature.library.domain.usecase

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import com.besha.recallai.core.domain.util.DataError
import com.besha.recallai.core.domain.util.PdfImportError
import com.besha.recallai.core.domain.util.PdfLimits
import com.besha.recallai.core.domain.util.Result
import com.besha.recallai.core.model.StagedPdf
import com.besha.recallai.core.testing.FakeDocumentRepository
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource

/*
 * Break vectors: exactly-at-limit vs one-over for bytes and pages, zero pages, a staging error
 * (must not try to discard or upload), and a failed start (staged copy must not leak).
 */
class UploadPdfUseCaseTest {

    private val repository = FakeDocumentRepository()
    private val upload = UploadPdfUseCase(repository)

    private fun staged(bytes: Long = 1_000, pages: Int = 10) =
        StagedPdf(id = "doc-1", fileName = "a.pdf", sizeBytes = bytes, pageCount = pages)

    @Test
    fun `a PDF exactly at both limits is uploaded`() = runTest {
        val pdf = staged(bytes = PdfLimits.MAX_BYTES, pages = PdfLimits.MAX_PAGES)
        repository.stageResult = Result.Success(pdf)

        assertThat(upload("content://pdf/1")).isEqualTo(Result.Success(Unit))
        assertThat(repository.startedUploads).containsExactly(pdf)
        assertThat(repository.discarded).isEmpty()
        assertThat(repository.stageCalls).containsExactly("content://pdf/1" to PdfLimits.MAX_BYTES)
    }

    @Test
    fun `one byte over the limit is rejected and discarded`() = runTest {
        val pdf = staged(bytes = PdfLimits.MAX_BYTES + 1)
        repository.stageResult = Result.Success(pdf)

        assertThat(upload("u")).isEqualTo(Result.Error(PdfImportError.TOO_LARGE))
        assertThat(repository.startedUploads).isEmpty()
        assertThat(repository.discarded).containsExactly(pdf)
    }

    @Test
    fun `one page over the limit is rejected and discarded`() = runTest {
        val pdf = staged(pages = PdfLimits.MAX_PAGES + 1)
        repository.stageResult = Result.Success(pdf)

        assertThat(upload("u")).isEqualTo(Result.Error(PdfImportError.TOO_MANY_PAGES))
        assertThat(repository.discarded).containsExactly(pdf)
    }

    @Test
    fun `a PDF with no pages is rejected and discarded`() = runTest {
        val pdf = staged(pages = 0)
        repository.stageResult = Result.Success(pdf)

        assertThat(upload("u")).isEqualTo(Result.Error(PdfImportError.NO_PAGES))
        assertThat(repository.discarded).containsExactly(pdf)
    }

    @ParameterizedTest
    @EnumSource(PdfImportError::class)
    fun `a staging error passes through untouched`(error: PdfImportError) = runTest {
        repository.stageResult = Result.Error(error)

        assertThat(upload("u")).isEqualTo(Result.Error(error))
        assertThat(repository.startedUploads).isEmpty()
        assertThat(repository.discarded).isEmpty()
    }

    @Test
    fun `a failed start discards the staged copy and maps disk full`() = runTest {
        val pdf = staged()
        repository.stageResult = Result.Success(pdf)
        repository.startUploadResult = Result.Error(DataError.Local.DISK_FULL)

        assertThat(upload("u")).isEqualTo(Result.Error(PdfImportError.DISK_FULL))
        assertThat(repository.discarded).containsExactly(pdf)
    }
}
