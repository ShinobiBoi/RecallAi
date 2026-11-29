package com.besha.recallai.feature.ask.presentation.components

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.besha.recallai.core.designsystem.components.RecallButton
import com.besha.recallai.core.designsystem.theme.RecallIcons
import com.besha.recallai.core.model.ChatScope
import com.besha.recallai.feature.ask.R
import com.besha.recallai.feature.ask.presentation.ScopeOptionUi

/**
 * AskScope: "Everything", one collection (M7) or one Ready document. Apply switches the thread. Collections
 * with no Ready document are shown but can't be picked.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ScopeSheet(
    current: ChatScope,
    options: List<ScopeOptionUi>,
    readyDocumentCount: Int,
    onApply: (ChatScope) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedKey by rememberSaveable { mutableStateOf(current.key) }
    val collections = options.filter { it.scope is ChatScope.Collection }
    val documents = options.filter { it.scope is ChatScope.Document }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.scope_sheet_title), style = MaterialTheme.typography.headlineSmall)
            Text(
                stringResource(R.string.scope_sheet_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            LazyColumn(
                modifier = Modifier.heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(options.filter { it.scope == ChatScope.Everything }, key = { it.scope.key }) { option ->
                    ScopeOptionRow(option, readyDocumentCount, option.scope.key == selectedKey) {
                        selectedKey = option.scope.key
                    }
                }
                section(R.string.scope_section_collections, collections, readyDocumentCount, selectedKey) {
                    selectedKey = it
                }
                section(R.string.scope_section_documents, documents, readyDocumentCount, selectedKey) {
                    selectedKey = it
                }
            }
            RecallButton(
                text = stringResource(R.string.scope_apply),
                onClick = {
                    onApply(options.firstOrNull { it.scope.key == selectedKey }?.scope ?: ChatScope.Everything)
                },
            )
        }
    }
}

private fun LazyListScope.section(
    @StringRes label: Int,
    options: List<ScopeOptionUi>,
    readyDocumentCount: Int,
    selectedKey: String,
    onSelect: (String) -> Unit,
) {
    if (options.isEmpty()) return
    item(key = "label-$label") {
        Text(
            text = stringResource(label).uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.outline,
            modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
        )
    }
    items(options, key = { it.scope.key }) { option ->
        ScopeOptionRow(option, readyDocumentCount, option.scope.key == selectedKey) { onSelect(option.scope.key) }
    }
}

/** Stable key of a scope in this sheet (selection state and list keys). */
private val ChatScope.key: String
    get() = when (this) {
        ChatScope.Everything -> EVERYTHING
        is ChatScope.Document -> "document:$documentId"
        is ChatScope.Collection -> "collection:$collectionId"
    }

@Composable
private fun ScopeOptionRow(
    option: ScopeOptionUi,
    readyDocumentCount: Int,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.medium
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .alpha(if (option.isEnabled) 1f else 0.5f)
            .clip(shape)
            .background(if (selected) colors.primaryContainer.copy(alpha = 0.5f) else colors.surfaceContainerHigh)
            .border(1.dp, if (selected) colors.primary else colors.surfaceContainerHigh, shape)
            .selectable(selected = selected, enabled = option.isEnabled, role = Role.RadioButton, onClick = onSelect)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(colors.surface, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = when (option.scope) {
                    ChatScope.Everything -> RecallIcons.Library
                    is ChatScope.Collection -> RecallIcons.Folder
                    is ChatScope.Document -> RecallIcons.File
                },
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(20.dp),
            )
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = option.title ?: stringResource(R.string.scope_everything),
                style = MaterialTheme.typography.titleSmall,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val caption = when {
                option.title == null -> pluralStringResource(R.plurals.scope_everything_caption, readyDocumentCount, readyDocumentCount)
                option.readyCount == 0 -> stringResource(R.string.scope_collection_empty)
                option.readyCount != null ->
                    pluralStringResource(R.plurals.scope_collection_caption, option.readyCount, option.readyCount)
                option.pageCount != null -> pluralStringResource(R.plurals.scope_pages, option.pageCount, option.pageCount)
                else -> null
            }
            if (caption != null) {
                Text(caption, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        }
        RadioButton(
            selected = selected,
            onClick = null,
            colors = RadioButtonDefaults.colors(selectedColor = colors.primary),
        )
    }
}

private const val EVERYTHING = "everything"
