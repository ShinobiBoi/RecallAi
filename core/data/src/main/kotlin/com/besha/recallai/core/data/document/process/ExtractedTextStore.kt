package com.besha.recallai.core.data.document.process

import android.content.Context
import com.besha.recallai.core.domain.util.AppDispatchers
import com.besha.recallai.core.domain.util.Dispatcher
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.io.File
import javax.inject.Inject

/**
 * Extracted page text in `filesDir/text/{id}.json`, so the embedding phase and its retries don't
 * re-extract. Deleted when the document is ready, on retry and on sign-out.
 */
internal class ExtractedTextStore @Inject constructor(
    @param:ApplicationContext private val context: Context,
    @param:Dispatcher(AppDispatchers.IO) private val ioDispatcher: CoroutineDispatcher,
) {
    private val directory: File get() = File(context.filesDir, DIRECTORY).apply { mkdirs() }
    private val serializer = ListSerializer(String.serializer())

    private fun file(id: String) = File(directory, "$id.json")

    /** Null when nothing is cached or the file is unreadable (then the caller re-extracts). */
    suspend fun read(id: String): List<String>? = withContext(ioDispatcher) {
        val file = file(id)
        if (!file.exists()) return@withContext null
        runCatching { Json.decodeFromString(serializer, file.readText()) }.getOrNull()
    }

    suspend fun write(id: String, pages: List<String>) {
        withContext(ioDispatcher) {
            val target = file(id)
            val temp = File(target.parentFile, "${target.name}.tmp")
            temp.writeText(Json.encodeToString(serializer, pages))
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
        }
    }

    suspend fun delete(id: String) {
        withContext(ioDispatcher) { file(id).delete() }
    }

    suspend fun deleteAll() {
        withContext(ioDispatcher) { File(context.filesDir, DIRECTORY).deleteRecursively() }
    }

    private companion object {
        const val DIRECTORY = "text"
    }
}
