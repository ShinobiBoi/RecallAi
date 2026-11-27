package com.besha.recallai.core.data.pdf

import android.content.Context
import com.besha.recallai.core.data.log.DataLog
import com.besha.recallai.core.domain.util.AppDispatchers
import com.besha.recallai.core.domain.util.Dispatcher
import com.besha.recallai.core.model.PageRect
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import java.io.Writer
import javax.inject.Inject

/**
 * Where a passage sits on a PDF page, for the viewer highlight (M6). PdfBox gives each glyph's position,
 * already turned for the page rotation and measured from the top-left like the rendered bitmap.
 * Best effort: any failure means no highlight, never an error.
 */
internal class PdfPassageLocator @Inject constructor(
    @param:ApplicationContext private val context: Context,
    @param:Dispatcher(AppDispatchers.IO) private val ioDispatcher: CoroutineDispatcher,
) {
    suspend fun find(file: File, page: Int, passage: String): List<PageRect> = withContext(ioDispatcher) {
        if (passage.isBlank()) return@withContext emptyList()
        PDFBoxResourceLoader.init(context) // idempotent
        try {
            PDDocument.load(file, MemoryUsageSetting.setupTempFileOnly()).use { document ->
                if (page !in 1..document.numberOfPages) return@use emptyList()
                val glyphs = GlyphCollector().collect(document, page)
                val range = PassageMatcher.findGlyphs(glyphs, passage) ?: return@use emptyList()
                PassageMatcher.lineRects(glyphs, range).map { PageRect(it.left, it.top, it.right, it.bottom) }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            DataLog.w(DataLog.NET, "Passage lookup failed on page $page: ${e::class.simpleName}", e)
            emptyList()
        } catch (e: OutOfMemoryError) {
            emptyList()
        }
    }

    /** Records every glyph of one page as a [GlyphBox] in page fractions. */
    private class GlyphCollector : PDFTextStripper() {
        private val glyphs = mutableListOf<GlyphBox>()

        fun collect(document: PDDocument, page: Int): List<GlyphBox> {
            startPage = page
            endPage = page
            sortByPosition = true
            writeText(document, NullWriter)
            return glyphs
        }

        override fun writeString(text: String?, textPositions: MutableList<TextPosition>?) {
            textPositions?.forEach { position -> glyphs += position.toBox() }
        }

        private fun TextPosition.toBox(): GlyphBox {
            val width = pageWidth.takeIf { it > 0f } ?: 1f
            val height = pageHeight.takeIf { it > 0f } ?: 1f
            // y is the baseline; a line box reaches about one font size above it and a little below.
            val size = maxOf(fontSizeInPt, this.height, 1f)
            return GlyphBox(
                text = unicode.orEmpty(),
                left = (x / width).coerceIn(0f, 1f),
                top = ((y - size * 0.85f) / height).coerceIn(0f, 1f),
                right = ((x + this.width) / width).coerceIn(0f, 1f),
                bottom = ((y + size * 0.22f) / height).coerceIn(0f, 1f),
            )
        }
    }

    private object NullWriter : Writer() {
        override fun write(cbuf: CharArray, off: Int, len: Int) = Unit
        override fun flush() = Unit
        override fun close() = Unit
    }
}
