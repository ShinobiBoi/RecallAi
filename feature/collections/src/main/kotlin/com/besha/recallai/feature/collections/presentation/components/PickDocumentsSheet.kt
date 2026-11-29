package com.besha.recallai.feature.collections.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.besha.recallai.core.designsystem.components.DocThumb
import com.besha.recallai.core.designsystem.components.RecallButton
import com.besha.recallai.feature.collections.R
import com.besha.recallai.feature.collections.presentation.detail.CollectionDocumentUi
import com.besha.recallai.core.designsystem.R as DesignSystemR

/** "Add documents": the library's documents not in the collection yet, multi-select (`.sheet` + `.opt`). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PickDocumentsSheet(
    documents: List<CollectionDocumentUi>,
    selection: Set<String>,
    isAdding: Boolean,
    onToggle: (documentId: String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = { if (!isAdding) onDismiss() },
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
            Text(stringResource(R.string.pick_title), style = MaterialTheme.typography.headlineSmall)
            if (documents.isEmpty()) {
                Text(
                    text = stringResource(R.string.pick_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(documents, key = { it.id }) { document ->
                        PickRow(
                            document = document,
                            checked = document.id in selection,
                            enabled = !isAdding,
                            onToggle = { onToggle(document.id) },
                        )
                    }
                }
            }
            RecallButton(
                text = if (selection.isEmpty()) {
                    stringResource(R.string.pick_done)
                } else {
                    pluralStringResource(R.plurals.pick_add, selection.size, selection.size)
                },
                onClick = onConfirm,
                isLoading = isAdding,
            )
        }
    }
}

@Composable
private fun PickRow(
    document: CollectionDocumentUi,
    checked: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(if (checked) colors.primaryContainer.copy(alpha = 0.5f) else colors.surfaceContainerHigh)
            .toggleable(value = checked, enabled = enabled, role = Role.Checkbox, onValueChange = { onToggle() })
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        DocThumb(label = stringResource(DesignSystemR.string.doc_type_pdf), width = 36.dp, height = 46.dp, cornerRadius = 8.dp)
        Column(Modifier.weight(1f)) {
            Text(
                text = document.title,
                style = MaterialTheme.typography.titleSmall,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            document.pageCount?.let { pages ->
                Text(
                    text = pluralStringResource(R.plurals.pages_count, pages, pages),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
        }
        Checkbox(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
            colors = CheckboxDefaults.colors(checkedColor = colors.primary),
        )
    }
}
