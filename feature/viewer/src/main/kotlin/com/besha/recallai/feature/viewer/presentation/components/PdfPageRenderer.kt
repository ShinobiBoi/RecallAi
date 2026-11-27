package com.besha.recallai.feature.viewer.presentation.components

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.io.File
import java.util.concurrent.Executors

/** A rendered page and its shape (height / width of the PDF page). */
internal class RenderedPage(val bitmap: Bitmap, val aspectRatio: Float)

/**
 * Platform [PdfRenderer] for one file. PdfRenderer allows one page open at a time and isn't thread-safe,
 * so every call runs on this renderer's own single thread. [close] releases it after pending renders.
 */
internal class PdfPageRenderer(private val file: File) : Closeable {
    private val executor = Executors.newSingleThreadExecutor()
    private val dispatcher = executor.asCoroutineDispatcher()
    private val scope = CoroutineScope(SupervisorJob() + dispatcher)
    private var descriptor: ParcelFileDescriptor? = null
    private var renderer: PdfRenderer? = null

    /** Opens the file; returns the page count, or null when it isn't a readable PDF. */
    suspend fun open(): Int? = withContext(dispatcher) {
        runCatching {
            val fd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            descriptor = fd
            PdfRenderer(fd).also { renderer = it }.pageCount
        }.getOrNull()
    }

    /** Page [pageNumber] (1-based) [widthPx] wide, or null when it can't be rendered. */
    suspend fun render(pageNumber: Int, widthPx: Int): RenderedPage? = withContext(dispatcher) {
        val pdf = renderer ?: return@withContext null
        if (pageNumber !in 1..pdf.pageCount || widthPx <= 0) return@withContext null
        runCatching {
            pdf.openPage(pageNumber - 1).use { page ->
                val aspect = page.height.toFloat() / page.width.toFloat()
                val width = widthPx.coerceAtMost(MAX_BITMAP_WIDTH)
                val bitmap = Bitmap.createBitmap(width, (width * aspect).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
                // PDF pages are printed on white paper: the bitmap starts white in both themes.
                bitmap.eraseColor(android.graphics.Color.WHITE)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                RenderedPage(bitmap, aspect)
            }
        }.getOrNull()
    }

    override fun close() {
        scope.launch {
            runCatching { renderer?.close() }
            runCatching { descriptor?.close() }
            renderer = null
            descriptor = null
        }.invokeOnCompletion { executor.shutdown() }
    }

    private companion object {
        /** Keeps a zoomed page bitmap around 4096 × 5800 px (about 95 MB) at most. */
        const val MAX_BITMAP_WIDTH = 4096
    }
}
