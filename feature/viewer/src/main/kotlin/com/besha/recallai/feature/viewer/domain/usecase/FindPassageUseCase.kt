package com.besha.recallai.feature.viewer.domain.usecase

import com.besha.recallai.core.domain.repository.PdfRepository
import com.besha.recallai.core.model.PageRect
import javax.inject.Inject

/** Where the cited passage is on the page; empty when it can't be found (then there's no highlight). */
internal class FindPassageUseCase @Inject constructor(
    private val pdfRepository: PdfRepository,
) {
    suspend operator fun invoke(path: String, page: Int, passage: String): List<PageRect> =
        pdfRepository.findPassage(path, page, passage)
}
