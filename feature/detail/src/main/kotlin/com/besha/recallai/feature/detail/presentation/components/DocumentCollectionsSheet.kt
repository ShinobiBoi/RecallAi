package com.besha.recallai.feature.detail.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.besha.recallai.core.designsystem.components.RecallButton
import com.besha.recallai.core.designsystem.components.RecallButtonStyle
import com.besha.recallai.core.designsystem.theme.RecallIcons
import com.besha.recallai.feature.detail.R
import com.besha.recallai.feature.detail.presentation.DocumentCollectionUi

/** Which collections this document is in (M7): tick any number, "New collection", Done saves the change. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DocumentCollectionsSheet(
    collections: List<DocumentCollectionUi>,
    selection: Set<String>,
    isSaving: Boolean,
    onToggle: (collectionId: String) -> Unit,
    onNewCollection: () -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = { if (!isSaving) onDismiss() },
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
            Text(stringResource(R.string.collections_sheet_title), style = MaterialTheme.typography.headlineSmall)
            Text(
                text = stringResource(if (collections.isEmpty()) R.string.collections_sheet_empty else R.string.collections_sheet_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            LazyColumn(
                modifier = Modifier.heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(collections, key = { it.id }) { collection ->
                    CollectionOption(
                        name = collection.name,
                        checked = collection.id in selection,
                        enabled = !isSaving,
                        onToggle = { onToggle(collection.id) },
                    )
                }
            }
            RecallButton(
                text = stringResource(R.string.collections_sheet_new),
                onClick = onNewCollection,
                enabled = !isSaving,
                style = RecallButtonStyle.Outlined,
                leadingIcon = RecallIcons.Plus,
                height = 44.dp,
            )
            RecallButton(
                text = stringResource(R.string.collections_sheet_done),
                onClick = onConfirm,
                isLoading = isSaving,
            )
        }
    }
}

@Composable
private fun CollectionOption(name: String, checked: Boolean, enabled: Boolean, onToggle: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(MaterialTheme.shapes.medium)
            .background(if (checked) colors.primaryContainer.copy(alpha = 0.5f) else colors.surfaceContainerHigh)
            .toggleable(value = checked, enabled = enabled, role = Role.Checkbox, onValueChange = { onToggle() })
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(RecallIcons.Folder, contentDescription = null, tint = colors.primary, modifier = Modifier.size(20.dp))
        Text(
            text = name,
            style = MaterialTheme.typography.titleSmall,
            color = colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Checkbox(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
            colors = CheckboxDefaults.colors(checkedColor = colors.primary),
        )
    }
}
