package com.besha.recallai.core.data.pdf

import android.content.Context
import com.besha.recallai.core.data.database.DocumentDao
import com.besha.recallai.core.data.document.DocumentRemoteDataSource
import com.besha.recallai.core.data.document.PdfFileStore
import com.besha.recallai.core.domain.repository.PdfRepository
import com.besha.recallai.core.domain.util.AppDispatchers
import com.besha.recallai.core.domain.util.DataError
import com.besha.recallai.core.domain.util.Dispatcher
import com.besha.recallai.core.domain.util.Result
import com.besha.recallai.core.model.PageRect
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import javax.inject.Inject

/**
 * The viewer's PDF (M6): the upload copy in `filesDir/pdfs` when this device uploaded it, otherwise a
 * download into `cacheDir/pdfs` (the system may clear it; it is downloaded again then).
 */
internal class PdfRepositoryImpl @Inject constructor(
    @param:ApplicationContext private val context: Context,
    @param:Dispatcher(AppDispatchers.IO) private val ioDispatcher: CoroutineDispatcher,
    private val uploads: PdfFileStore,
    private val documentDao: DocumentDao,
    private val remote: DocumentRemoteDataSource,
    private val locator: PdfPassageLocator,
) : PdfRepository {

    private val cacheDirectory: File get() = File(context.cacheDir, CACHE_DIRECTORY).apply { mkdirs() }

    override suspend fun getPdfFile(documentId: String): Result<String, DataError> {
        val upload = uploads.file(documentId)
        if (withContext(ioDispatcher) { upload.isFile && upload.length() > 0 }) return Result.Success(upload.path)

        val cached = File(cacheDirectory, "$documentId.pdf")
        if (withContext(ioDispatcher) { cached.isFile && cached.length() > 0 }) return Result.Success(cached.path)

        val document = documentDao.getById(documentId) ?: return Result.Error(DataError.Local.NOT_FOUND)
        return when (val download = remote.downloadPdf(document.storagePath)) {
            is Result.Error -> download
            is Result.Success -> withContext(ioDispatcher) {
                try {
                    // Write next to it first, so a half-written file is never taken for the PDF.
                    val partial = File(cacheDirectory, "$documentId.pdf.part")
                    partial.writeBytes(download.data)
                    if (!partial.renameTo(cached)) throw IOException("rename failed")
                    Result.Success(cached.path)
                } catch (e: IOException) {
                    Result.Error(DataError.Local.DISK_FULL)
                }
            }
        }
    }

    override suspend fun findPassage(path: String, page: Int, passage: String): List<PageRect> =
        locator.find(File(path), page, passage)

    override suspend fun clearCache() {
        withContext(ioDispatcher) { File(context.cacheDir, CACHE_DIRECTORY).deleteRecursively() }
    }

    private companion object {
        const val CACHE_DIRECTORY = "pdfs"
    }
}
