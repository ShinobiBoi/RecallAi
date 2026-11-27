package com.besha.recallai.core.designsystem.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import com.besha.recallai.core.designsystem.theme.RecallIcons
import com.besha.recallai.core.designsystem.theme.RecallTheme

/** Where a pipeline stage is (design `.step`). */
enum class StageState { Done, Active, Waiting, Failed, Skipped }

/**
 * One pipeline stage: a 28 dp step marker (number, check, spinning refresh or cross), a title with an
 * optional detail line, an optional trailing label and, while active, an optional progress bar (0f–1f).
 */
@Composable
fun StageRow(
    number: Int,
    title: String,
    state: StageState,
    modifier: Modifier = Modifier,
    detail: String? = null,
    trailing: String? = null,
    progress: Float? = null,
) {
    val colors = MaterialTheme.colorScheme
    val extended = RecallTheme.extendedColors
    val muted = state == StageState.Waiting || state == StageState.Skipped
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = if (progress != null) Alignment.Top else Alignment.CenterVertically,
    ) {
        when (state) {
            StageState.Done -> StepMarker(extended.readyContainer, extended.ready) { StepIcon(RecallIcons.Check) }
            StageState.Active -> StepMarker(extended.processingContainer, extended.processing) {
                SpinningIcon(RecallIcons.Refresh)
            }
            StageState.Failed -> StepMarker(colors.errorContainer, colors.error) { StepIcon(RecallIcons.Close) }
            StageState.Waiting, StageState.Skipped -> StepMarker(colors.surfaceContainer, colors.outline) {
                Text(
                    text = number.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (muted) colors.onSurfaceVariant else colors.onSurface,
                )
                if (detail != null) {
                    Text(text = detail, style = MaterialTheme.typography.bodySmall, color = colors.outline)
                }
            }
            if (progress != null) RecallProgressBar(progress = progress, modifier = Modifier.fillMaxWidth())
        }
        if (trailing != null) {
            val active = state == StageState.Active
            Text(
                text = trailing,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = if (active) FontWeight.SemiBold else null,
                color = if (active) extended.processing else colors.outline,
            )
        }
    }
}

@Composable
private fun StepMarker(container: Color, content: Color, icon: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .background(container, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides content) { icon() }
    }
}

@Composable
private fun StepIcon(icon: ImageVector, modifier: Modifier = Modifier) {
    Icon(imageVector = icon, contentDescription = null, modifier = modifier.size(16.dp))
}

@Composable
private fun SpinningIcon(icon: ImageVector) {
    val transition = rememberInfiniteTransition(label = "stageSpin")
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 1200, easing = LinearEasing), RepeatMode.Restart),
        label = "stageSpinRotation",
    )
    StepIcon(icon, Modifier.graphicsLayer { rotationZ = rotation })
}

@PreviewLightDark
@Composable
private fun StageRowPreview() {
    RecallTheme {
        Column(
            Modifier
                .background(MaterialTheme.colorScheme.surface)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            StageRow(1, "Extracting text", StageState.Done, detail = "48 of 48 pages", trailing = "Done")
            StageRow(2, "Embedding passages", StageState.Active, detail = "62%", trailing = "Now", progress = 0.62f)
            StageRow(3, "Summarizing", StageState.Waiting, trailing = "Waiting")
            StageRow(1, "Extracting text", StageState.Failed, detail = "Stopped")
            StageRow(2, "Embedding passages", StageState.Skipped, trailing = "Skipped")
        }
    }
}
