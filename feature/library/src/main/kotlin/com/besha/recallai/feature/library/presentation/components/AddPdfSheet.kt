package com.besha.recallai.feature.library.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import com.besha.recallai.core.designsystem.components.RecallButton
import com.besha.recallai.core.designsystem.components.RecallButtonStyle
import com.besha.recallai.core.designsystem.theme.RecallIcons
import com.besha.recallai.core.designsystem.theme.RecallTheme
import com.besha.recallai.core.domain.util.PdfLimits
import com.besha.recallai.feature.library.R
import com.besha.recallai.core.designsystem.R as DesignSystemR

/** The Add sheet (AddContent.html), MVP version: only "Upload PDF". */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddPdfSheet(
    onUploadPdfClick: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        // 28 dp top corners, the design's `.sheet` radius.
        shape = BottomSheetDefaults.ExpandedShape,
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                width = 36.dp,
                height = 4.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
            )
        },
    ) {
        AddPdfSheetContent(onUploadPdfClick = onUploadPdfClick, onCancel = onDismiss)
    }
}

@Composable
private fun AddPdfSheetContent(
    onUploadPdfClick: () -> Unit,
    onCancel: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
    ) {
        Text(
            text = stringResource(R.string.add_sheet_title),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.add_sheet_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(20.dp))
        UploadPdfOption(onClick = onUploadPdfClick)
        Spacer(Modifier.height(16.dp))
        RecallButton(
            text = stringResource(DesignSystemR.string.action_cancel),
            onClick = onCancel,
            style = RecallButtonStyle.Tonal,
            height = 48.dp,
        )
    }
}

/** `.opt` row: icon tile, title + caption, chevron. */
@Composable
private fun UploadPdfOption(onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = colors.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(colors.surface, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(RecallIcons.Upload, contentDescription = null, tint = colors.primary)
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.add_sheet_upload_pdf),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface,
                )
                Text(
                    text = stringResource(
                        R.string.add_sheet_upload_pdf_caption,
                        PdfLimits.MAX_BYTES / (1024 * 1024),
                        PdfLimits.MAX_PAGES,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.outline,
                )
            }
            Icon(
                imageVector = RecallIcons.ChevronRight,
                contentDescription = null,
                tint = colors.outline,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@PreviewLightDark
@Composable
private fun AddPdfSheetContentPreview() {
    RecallTheme {
        Surface(color = MaterialTheme.colorScheme.surface) {
            AddPdfSheetContent(onUploadPdfClick = {}, onCancel = {})
        }
    }
}
