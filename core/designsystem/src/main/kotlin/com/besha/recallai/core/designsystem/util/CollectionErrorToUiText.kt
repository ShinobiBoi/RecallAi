package com.besha.recallai.core.designsystem.util

import com.besha.recallai.core.designsystem.R
import com.besha.recallai.core.domain.usecase.ValidateCollectionNameUseCase
import com.besha.recallai.core.domain.util.CollectionError
import com.besha.recallai.core.domain.util.CollectionNameError

/** Collection name problems (M7); shown under the name field. */
fun CollectionNameError.toUiText(): UiText = when (this) {
    CollectionNameError.EMPTY -> UiText.StringResource(R.string.collection_name_empty)
    CollectionNameError.TOO_LONG ->
        UiText.StringResource(R.string.collection_name_too_long, arrayOf(ValidateCollectionNameUseCase.MAX_LENGTH))
    CollectionNameError.DUPLICATE -> UiText.StringResource(R.string.collection_name_duplicate)
}

fun CollectionError.toUiText(): UiText = when (this) {
    is CollectionError.Name -> error.toUiText()
    is CollectionError.Data -> error.toUiText()
}
