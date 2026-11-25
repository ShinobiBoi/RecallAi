package com.besha.recallai.core.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import com.besha.recallai.core.designsystem.R
import com.besha.recallai.core.designsystem.theme.RecallTheme
import com.besha.recallai.core.model.DocumentStatus

/**
 * [StatusBadge] for a document: Uploading / Processing (amber), Ready (green), Failed (red).
 * The extracting, embedding and summarizing stages all read "Processing" (design `.bdg.am`).
 */
@Composable
fun DocumentStatusBadge(
    status: DocumentStatus,
    modifier: Modifier = Modifier,
) {
    val extended = RecallTheme.extendedColors
    val colors = MaterialTheme.colorScheme
    when (status) {
        DocumentStatus.READY -> StatusBadge(
            text = stringResource(R.string.status_ready),
            containerColor = extended.readyContainer,
            contentColor = extended.ready,
            modifier = modifier,
        )
        DocumentStatus.FAILED -> StatusBadge(
            text = stringResource(R.string.status_failed),
            containerColor = colors.errorContainer,
            contentColor = colors.error,
            modifier = modifier,
        )
        DocumentStatus.UPLOADING -> StatusBadge(
            text = stringResource(R.string.status_uploading),
            containerColor = extended.processingContainer,
            contentColor = extended.processing,
            modifier = modifier,
        )
        DocumentStatus.EXTRACTING,
        DocumentStatus.EMBEDDING,
        DocumentStatus.SUMMARIZING -> StatusBadge(
            text = stringResource(R.string.status_processing),
            containerColor = extended.processingContainer,
            contentColor = extended.processing,
            modifier = modifier,
        )
    }
}

@PreviewLightDark
@Composable
private fun DocumentStatusBadgePreview() {
    RecallTheme {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                DocumentStatus.UPLOADING,
                DocumentStatus.EXTRACTING,
                DocumentStatus.READY,
                DocumentStatus.FAILED,
            ).forEach { DocumentStatusBadge(it) }
        }
    }
}
