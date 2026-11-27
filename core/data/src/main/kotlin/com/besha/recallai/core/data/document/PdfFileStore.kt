package com.besha.recallai.core.data.document

import android.content.Context
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import com.besha.recallai.core.domain.util.AppDispatchers
import com.besha.recallai.core.domain.util.Dispatcher
import com.besha.recallai.core.domain.util.PdfImportError
import com.besha.recallai.core.domain.util.Result
import com.besha.recallai.core.model.StagedPdf
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.UUID
import javax.inject.Inject

/**
 * Local PDF copies in `filesDir/pdfs/{id}.pdf`. A picked content URI may lose its read permission
 * after process death, so the file is copied in before anything is queued.
 */
internal class PdfFileStore @Inject constructor(
    @param:ApplicationContext private val context: Context,
    @param:Dispatcher(AppDispatchers.IO) private val ioDispatcher: CoroutineDispatcher,
) {
    private val directory: File get() = File(context.filesDir, DIRECTORY).apply { mkdirs() }

    fun file(id: String): File = File(directory, "$id.pdf")

    suspend fun stage(uriString: String, maxBytes: Long): Result<StagedPdf, PdfImportError> =
        withContext(ioDispatcher) {
            val uri = Uri.parse(uriString)
            val (displayName, declaredSize) = queryNameAndSize(uri)
            if (declaredSize != null && declaredSize > maxBytes) {
                return@withContext Result.Error(PdfImportError.TOO_LARGE)
            }

            val id = UUID.randomUUID().toString()
            val target = file(id)
            val copied: Result<Long, PdfImportError> = try {
                val input = context.contentResolver.openInputStream(uri)
                if (input == null) Result.Error(PdfImportError.NOT_A_PDF) else input.use { copyPdf(it, target, maxBytes) }
            } catch (e: CancellationException) {
                target.delete()
                throw e
            } catch (e: Exception) {
                Result.Error(e.toImportError())
            }
            val size = when (copied) {
                is Result.Error -> {
                    target.delete()
                    return@withContext copied
                }
                is Result.Success -> copied.data
            }

            val pageCount = try {
                ParcelFileDescriptor.open(target, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                    val renderer = PdfRenderer(fd)
                    try { renderer.pageCount } finally { renderer.close() }
                }
            } catch (e: Exception) {
                // Password-protected (SecurityException) or corrupt (IOException).
                target.delete()
                return@withContext Result.Error(PdfImportError.UNREADABLE)
            }

            Result.Success(
                StagedPdf(
                    id = id,
                    fileName = displayName?.takeIf { it.isNotBlank() } ?: uri.lastPathSegment ?: "$id.pdf",
                    sizeBytes = size,
                    pageCount = pageCount,
                ),
            )
        }

    suspend fun delete(id: String) {
        withContext(ioDispatcher) { file(id).delete() }
    }

    suspend fun deleteAll() {
        withContext(ioDispatcher) { File(context.filesDir, DIRECTORY).deleteRecursively() }
    }

    suspend fun exists(id: String): Boolean = withContext(ioDispatcher) { file(id).exists() }

    /** Restores a local copy (e.g. downloaded from Storage for re-processing). Writes atomically. */
    suspend fun write(id: String, bytes: ByteArray) {
        withContext(ioDispatcher) {
            val target = file(id)
            val temp = File(target.parentFile, "${target.name}.tmp")
            temp.writeBytes(bytes)
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
        }
    }

    suspend fun readBytes(id: String): ByteArray? = withContext(ioDispatcher) {
        file(id).takeIf { it.exists() }?.readBytes()
    }

    /** Copies at most [maxBytes] bytes after checking the `%PDF-` header. Returns the size. */
    private fun copyPdf(input: InputStream, target: File, maxBytes: Long): Result<Long, PdfImportError> {
        val header = ByteArray(PDF_MAGIC.size)
        val headerRead = input.readFully(header)
        if (headerRead < header.size || !header.contentEquals(PDF_MAGIC)) {
            return Result.Error(PdfImportError.NOT_A_PDF)
        }

        var total = headerRead.toLong()
        target.outputStream().use { output ->
            output.write(header)
            val buffer = ByteArray(BUFFER_SIZE)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                total += read
                if (total > maxBytes) return Result.Error(PdfImportError.TOO_LARGE)
                output.write(buffer, 0, read)
            }
        }
        return Result.Success(total)
    }

    private fun InputStream.readFully(buffer: ByteArray): Int {
        var offset = 0
        while (offset < buffer.size) {
            val read = read(buffer, offset, buffer.size - offset)
            if (read < 0) break
            offset += read
        }
        return offset
    }

    private fun queryNameAndSize(uri: Uri): Pair<String?, Long?> = try {
        context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
            null,
            null,
            null,
        )?.use { cursor ->
            if (!cursor.moveToFirst()) {
                null to null
            } else {
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                val name = if (nameIndex >= 0 && !cursor.isNull(nameIndex)) cursor.getString(nameIndex) else null
                val size = if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) cursor.getLong(sizeIndex) else null
                name to size
            }
        } ?: (null to null)
    } catch (e: Exception) {
        null to null
    }

    private fun Exception.toImportError(): PdfImportError =
        if (this is IOException && message.orEmpty().contains("ENOSPC")) PdfImportError.DISK_FULL
        else PdfImportError.NOT_A_PDF

    private companion object {
        const val DIRECTORY = "pdfs"
        const val BUFFER_SIZE = 64 * 1024
        val PDF_MAGIC = "%PDF-".toByteArray(Charsets.US_ASCII)
    }
}
