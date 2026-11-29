package com.besha.recallai.feature.collections.presentation

import androidx.compose.runtime.Immutable
import com.besha.recallai.core.designsystem.util.UiText

/** The create/rename dialog. [renamingId] null = a new collection. */
@Immutable
internal data class NameDialogUi(
    val renamingId: String?,
    val name: String,
    val error: UiText? = null,
    val isSaving: Boolean = false,
)
