package com.besha.recallai.core.domain.usecase

import com.besha.recallai.core.domain.util.CollectionNameError
import com.besha.recallai.core.domain.util.Result
import com.besha.recallai.core.model.Collection
import javax.inject.Inject

/**
 * Checks a collection name and returns it normalized: invisible format characters (zero-width space, BOM...)
 * removed, runs of whitespace made one space, trimmed. Length is counted in code points, like the server's
 * `char_length` check. [existing] is used for the case-insensitive duplicate check; [renamingId] is skipped.
 */
class ValidateCollectionNameUseCase @Inject constructor() {

    operator fun invoke(
        name: String,
        existing: List<Collection>,
        renamingId: String? = null,
    ): Result<String, CollectionNameError> {
        val clean = normalize(name)
        return when {
            clean.isEmpty() -> Result.Error(CollectionNameError.EMPTY)
            clean.codePointCount(0, clean.length) > MAX_LENGTH -> Result.Error(CollectionNameError.TOO_LONG)
            existing.any { it.id != renamingId && it.name.lowercase() == clean.lowercase() } ->
                Result.Error(CollectionNameError.DUPLICATE)
            else -> Result.Success(clean)
        }
    }

    private fun normalize(name: String): String {
        val visible = StringBuilder()
        var i = 0
        while (i < name.length) {
            val cp = name.codePointAt(i)
            if (Character.getType(cp) != Character.FORMAT.toInt()) visible.appendCodePoint(cp)
            i += Character.charCount(cp)
        }
        return visible.toString().replace(WHITESPACE, " ").trim()
    }

    companion object {
        const val MAX_LENGTH = 40
        private val WHITESPACE = Regex("\\s+")
    }
}
