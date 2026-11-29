package com.besha.recallai.feature.detail.presentation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import com.besha.recallai.core.designsystem.components.DocThumb
import com.besha.recallai.core.designsystem.components.DocumentStatusBadge
import com.besha.recallai.core.designsystem.components.RecallButton
import com.besha.recallai.core.designsystem.components.RecallButtonStyle
import com.besha.recallai.core.designsystem.theme.RecallIcons
import com.besha.recallai.core.designsystem.theme.RecallTheme
import com.besha.recallai.core.designsystem.util.fileSizeText
import com.besha.recallai.core.designsystem.util.relativeTimeText
import com.besha.recallai.core.model.DocumentStatus
import com.besha.recallai.core.model.RelativeTime
import com.besha.recallai.feature.detail.R
import com.besha.recallai.feature.detail.presentation.DocumentInfoUi
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import com.besha.recallai.core.designsystem.R as DesignSystemR

/** Thumb, file name, "48 pages · 6.2 MB · 3 hours ago" and the status badge (top of both tabs). */
@Composable
internal fun DocumentHeader(info: DocumentInfoUi, status: DocumentStatus, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        DocThumb(label = stringResource(DesignSystemR.string.doc_type_pdf))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = info.fileName,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = headerMeta(info),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline,
            )
        }
        DocumentStatusBadge(status)
    }
}

@Composable
private fun headerMeta(info: DocumentInfoUi): String {
    val sizeAndTime = stringResource(R.string.meta_separator, fileSizeText(info.sizeBytes), relativeTimeText(info.addedAt))
    val pages = info.pageCount ?: return sizeAndTime
    return stringResource(R.string.meta_separator, pluralStringResource(R.plurals.page_count, pages, pages), sizeAndTime)
}

/** DetailInfo.html without Tags and "Open original". [collectionsValue] is the Collection row's value (M7). */
@Composable
internal fun DetailsSection(
    info: DocumentInfoUi,
    status: DocumentStatus,
    isDeleting: Boolean,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    collectionsValue: String? = null,
    onCollectionsClick: () -> Unit = {},
) {
    val unknown = stringResource(R.string.info_unknown)
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(20.dp)) {
        if (collectionsValue != null) {
            Card(
                onClick = onCollectionsClick,
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 44.dp)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(RecallIcons.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Text(
                        text = stringResource(R.string.info_collection),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = collectionsValue,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(RecallIcons.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(18.dp))
                }
            }
        }
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            KeyValueRow(stringResource(R.string.info_file), info.fileName)
            RowDivider()
            KeyValueRow(stringResource(R.string.info_pages), info.pageCount?.let(::formatCount) ?: unknown)
            RowDivider()
            KeyValueRow(stringResource(R.string.info_size), fileSizeText(info.sizeBytes))
            RowDivider()
            KeyValueRow(
                stringResource(R.string.info_added),
                info.addedOn.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)),
            )
            RowDivider()
            KeyValueRow(stringResource(R.string.info_passages), formatCount(info.passagesIndexed))
            RowDivider()
            KeyValueRow(stringResource(R.string.info_status)) { DocumentStatusBadge(status) }
        }
        RecallButton(
            text = stringResource(R.string.action_delete_document),
            onClick = onDelete,
            style = RecallButtonStyle.Danger,
            isLoading = isDeleting,
            leadingIcon = RecallIcons.Trash,
            height = 48.dp,
        )
    }
}

private fun formatCount(value: Int): String = NumberFormat.getIntegerInstance().format(value)

@Composable
private fun RowDivider() {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun KeyValueRow(label: String, value: String) {
    KeyValueRow(label) {
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The design's `.kv` row: label on the left, value on the right, at least 44 dp tall. */
@Composable
private fun KeyValueRow(label: String, value: @Composable () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.End) { value() }
    }
}

/** Confirm before deleting (decision 4 of M4). */
@Composable
internal fun DeleteDocumentDialog(title: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.delete_dialog_title, title)) },
        text = { Text(stringResource(R.string.delete_dialog_body)) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.delete_confirm), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.delete_cancel)) }
        },
        containerColor = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.extraLarge,
    )
}

internal val PreviewInfo = DocumentInfoUi(
    fileName = "Learning_Science.pdf",
    pageCount = 48,
    sizeBytes = 6_200_000,
    addedAt = RelativeTime.HoursAgo(3),
    addedOn = LocalDate.of(2026, 11, 20),
    passagesIndexed = 1184,
)

@PreviewLightDark
@Composable
private fun DetailsSectionPreview() {
    RecallTheme {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            DocumentHeader(PreviewInfo, DocumentStatus.READY)
            DetailsSection(PreviewInfo, DocumentStatus.READY, isDeleting = false, onDelete = {})
        }
    }
}

@PreviewLightDark
@Composable
private fun DeleteDocumentDialogPreview() {
    RecallTheme { DeleteDocumentDialog(title = "Learning Science", onConfirm = {}, onDismiss = {}) }
}
