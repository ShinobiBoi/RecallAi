package com.besha.recallai.feature.search.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import com.besha.recallai.core.designsystem.theme.RecallIcons
import com.besha.recallai.core.designsystem.theme.RecallTheme
import com.besha.recallai.feature.search.R
import com.besha.recallai.feature.search.presentation.SearchScopeOptionUi

/** What Search reads (M7): "All documents" or a collection. Same look as Ask's scope chip (`.chip.on`). */
@Composable
internal fun SearchScopeChip(
    collectionName: String?,
    isCollection: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val label = collectionName ?: stringResource(if (isCollection) R.string.scope_collection else R.string.scope_all)
    val description = stringResource(R.string.cd_scope, label)
    Row(
        modifier = modifier
            .heightIn(min = 36.dp)
            .widthIn(max = 260.dp)
            .clip(MaterialTheme.shapes.small)
            .background(colors.primaryContainer)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = description }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            imageVector = if (isCollection) RecallIcons.Folder else RecallIcons.Library,
            contentDescription = null,
            tint = colors.onPrimaryContainer,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = colors.onPrimaryContainer,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        Icon(RecallIcons.ChevronDown, contentDescription = null, tint = colors.onPrimaryContainer, modifier = Modifier.size(16.dp))
    }
}

/** Picks the search scope; a tap applies it right away (and searches again if results are showing). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SearchScopeSheet(
    selectedCollectionId: String?,
    options: List<SearchScopeOptionUi>,
    onSelect: (collectionId: String?) -> Unit,
    onDismiss: () -> Unit,
) {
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
            LazyColumn(
                modifier = Modifier.heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item(key = "all") {
                    ScopeRow(
                        icon = RecallIcons.Library,
                        title = stringResource(R.string.scope_all),
                        caption = stringResource(R.string.scope_all_caption),
                        selected = selectedCollectionId == null,
                        enabled = true,
                        onClick = { onSelect(null) },
                    )
                }
                if (options.isNotEmpty()) {
                    item(key = "label") {
                        Text(
                            text = stringResource(R.string.scope_section_collections).uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline,
                            modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
                        )
                    }
                }
                items(options, key = { it.collectionId }) { option ->
                    ScopeRow(
                        icon = RecallIcons.Folder,
                        title = option.name,
                        caption = if (option.isEnabled) {
                            pluralStringResource(R.plurals.scope_documents, option.documentCount, option.documentCount)
                        } else {
                            stringResource(R.string.scope_collection_empty)
                        },
                        selected = option.collectionId == selectedCollectionId,
                        enabled = option.isEnabled,
                        onClick = { onSelect(option.collectionId) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ScopeRow(
    icon: ImageVector,
    title: String,
    caption: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.medium
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .alpha(if (enabled) 1f else 0.5f)
            .clip(shape)
            .background(if (selected) colors.primaryContainer.copy(alpha = 0.5f) else colors.surfaceContainerHigh)
            .border(1.dp, if (selected) colors.primary else colors.surfaceContainerHigh, shape)
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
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
            Icon(icon, contentDescription = null, tint = colors.primary, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(caption, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        RadioButton(
            selected = selected,
            onClick = null,
            enabled = enabled,
            colors = RadioButtonDefaults.colors(selectedColor = colors.primary),
        )
    }
}

@PreviewLightDark
@Composable
private fun SearchScopeChipPreview() {
    RecallTheme {
        Column(
            Modifier
                .background(MaterialTheme.colorScheme.background)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SearchScopeChip(collectionName = null, isCollection = false, onClick = {})
            SearchScopeChip(collectionName = "Subject A", isCollection = true, onClick = {})
        }
    }
}
