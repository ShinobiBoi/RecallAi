package com.besha.recallai.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.besha.recallai.core.designsystem.theme.RecallIcons
import com.besha.recallai.core.designsystem.theme.RecallTheme

/** Document thumbnail tile (`.th`): a tinted rounded tile with a short type label like "PDF". */
@Composable
fun DocThumb(
    label: String,
    modifier: Modifier = Modifier,
    width: Dp = 52.dp,
    height: Dp = 68.dp,
    cornerRadius: Dp = 12.dp,
    muted: Boolean = false,
    isError: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val container = when {
        isError -> colors.errorContainer
        muted -> colors.surfaceContainerHighest
        else -> colors.primaryContainer
    }
    val content = when {
        isError -> colors.error
        muted -> colors.onSurfaceVariant
        else -> colors.onPrimaryContainer
    }
    Box(
        modifier = modifier
            .size(width, height)
            .background(
                color = container,
                shape = RoundedCornerShape(cornerRadius),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.04.em,
            color = content,
        )
    }
}

/** Status pill with a leading dot (`.bdg`), e.g. Ready / Processing / Failed. */
@Composable
fun StatusBadge(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .height(24.dp)
            .background(containerColor, RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            Modifier
                .size(7.dp)
                .background(contentColor, CircleShape)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = contentColor,
        )
    }
}

/** Citation chip (`.cit`): "file · p.12" pill in the accent tonal colour. */
@Composable
fun CitationChip(
    text: String,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = RecallIcons.File,
    height: Dp = 30.dp,
) {
    Row(
        modifier = modifier
            .height(height)
            .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(height / 2))
            .padding(start = if (leadingIcon != null) 9.dp else 10.dp, end = if (leadingIcon != null) 12.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(14.dp),
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
    }
}

@PreviewLightDark
@Composable
private fun DocumentBitsPreview() {
    RecallTheme {
        Column(
            Modifier
                .background(MaterialTheme.colorScheme.background)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DocThumb(label = "PDF")
                DocThumb(label = "PDF", muted = true, width = 40.dp, height = 52.dp, cornerRadius = 10.dp)
            }
            StatusBadge(
                text = "Ready",
                containerColor = RecallTheme.extendedColors.readyContainer,
                contentColor = RecallTheme.extendedColors.ready,
            )
            CitationChip(text = "Lease_2026.pdf · p.7")
        }
    }
}
