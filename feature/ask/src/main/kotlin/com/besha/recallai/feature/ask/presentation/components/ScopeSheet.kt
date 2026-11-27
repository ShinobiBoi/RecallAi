package com.besha.recallai.feature.ask.presentation.components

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

/** AskScope: "Everything" or one Ready document (Collection is out of scope). Apply switches the thread. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ScopeSheet(
    current: ChatScope,
    options: List<ScopeOptionUi>,
    readyDocumentCount: Int,
    onApply: (ChatScope) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedKey by rememberSaveable { mutableStateOf(current.documentIdOrNull ?: EVERYTHING) }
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
                items(options, key = { it.scope.documentIdOrNull ?: EVERYTHING }) { option ->
                    val key = option.scope.documentIdOrNull ?: EVERYTHING
                    ScopeOptionRow(
                        option = option,
                        readyDocumentCount = readyDocumentCount,
                        selected = key == selectedKey,
                        onSelect = { selectedKey = key },
                    )
                }
            }
            RecallButton(
                text = stringResource(R.string.scope_apply),
                onClick = {
                    onApply(if (selectedKey == EVERYTHING) ChatScope.Everything else ChatScope.Document(selectedKey))
                },
            )
        }
    }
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
            .clip(shape)
            .background(if (selected) colors.primaryContainer.copy(alpha = 0.5f) else colors.surfaceContainerHigh)
            .border(1.dp, if (selected) colors.primary else colors.surfaceContainerHigh, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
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
                imageVector = if (option.title == null) RecallIcons.Library else RecallIcons.File,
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
