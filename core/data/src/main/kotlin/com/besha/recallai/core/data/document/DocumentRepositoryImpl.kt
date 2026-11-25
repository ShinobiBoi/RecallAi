package com.besha.recallai.core.data.document

import android.database.sqlite.SQLiteFullException
import com.besha.recallai.core.data.database.DocumentDao
import com.besha.recallai.core.data.database.DocumentEntity
import com.besha.recallai.core.data.document.upload.UploadScheduler
import com.besha.recallai.core.domain.repository.DocumentRepository
import com.besha.recallai.core.domain.util.DataError
import com.besha.recallai.core.domain.util.EmptyResult
import com.besha.recallai.core.domain.util.PdfImportError
import com.besha.recallai.core.domain.util.Result
import com.besha.recallai.core.model.Document
import com.besha.recallai.core.model.DocumentStatus
import com.besha.recallai.core.model.StagedPdf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import javax.inject.Inject

internal class DocumentRepositoryImpl @Inject constructor(
    private val dao: DocumentDao,
    private val remote: DocumentRemoteDataSource,
    private val files: PdfFileStore,
    private val uploadScheduler: UploadScheduler,
) : DocumentRepository {

    /** Scoped to the signed-in user, so another account's cached rows never show. */
    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeDocuments(): Flow<List<Document>> = remote.userId.flatMapLatest { userId ->
        if (userId == null) flowOf(emptyList())
        else dao.observeForUser(userId).map { rows -> rows.map { it.toDocument() } }
    }

    override suspend fun refresh(): EmptyResult<DataError.Network> {
        val userId = remote.currentUserId() ?: return Result.Error(DataError.Network.UNAUTHORIZED)
        return when (val result = remote.fetchDocuments()) {
            is Result.Error -> result
            is Result.Success -> {
                dao.replaceFromServer(userId, result.data.map { it.toEntity() })
                Result.Success(Unit)
            }
        }
    }

    override suspend fun stagePdf(uri: String, maxBytes: Long): Result<StagedPdf, PdfImportError> =
        files.stage(uri, maxBytes)

    override suspend fun startUpload(staged: StagedPdf): EmptyResult<DataError.Local> {
        val userId = remote.currentUserId() ?: return Result.Error(DataError.Local.UNKNOWN)
        val entity = DocumentEntity(
            id = staged.id,
            userId = userId,
            title = titleFromFileName(staged.fileName),
            fileName = staged.fileName,
            storagePath = "$userId/${staged.id}.pdf",
            sizeBytes = staged.sizeBytes,
            pageCount = staged.pageCount,
            status = DocumentStatus.UPLOADING.wireName,
            progress = 0,
            error = null,
            createdAtMillis = System.currentTimeMillis(),
            isLocalOnly = true,
        )
        try {
            dao.upsert(entity)
        } catch (e: CancellationException) {
            throw e
        } catch (e: SQLiteFullException) {
            return Result.Error(DataError.Local.DISK_FULL)
        } catch (e: Exception) {
            return Result.Error(DataError.Local.UNKNOWN)
        }
        uploadScheduler.enqueue(staged.id)
        return Result.Success(Unit)
    }

    override suspend fun discardStaged(staged: StagedPdf) {
        files.delete(staged.id)
    }

    override suspend fun clearLocalData() {
        uploadScheduler.cancelAll()
        dao.deleteAll()
        files.deleteAll()
    }
}
