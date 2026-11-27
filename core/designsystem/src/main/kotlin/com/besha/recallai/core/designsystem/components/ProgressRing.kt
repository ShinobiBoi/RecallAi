package com.besha.recallai.core.designsystem.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.besha.recallai.core.designsystem.R
import com.besha.recallai.core.designsystem.theme.RecallTheme

/** The design's `.ring`: a 96 dp circular progress in the accent colour with the percentage inside. */
@Composable
fun ProgressRing(
    percent: Int,
    modifier: Modifier = Modifier,
    size: Dp = 96.dp,
) {
    val value = percent.coerceIn(0, 100)
    val animated by animateFloatAsState(targetValue = value / 100f, label = "progressRing")
    val description = stringResource(R.string.cd_progress_percent, value)
    Box(
        modifier = modifier
            .size(size)
            .clearAndSetSemantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(
            progress = { animated },
            modifier = Modifier.size(size),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            strokeWidth = size * RING_STROKE_FRACTION,
            strokeCap = StrokeCap.Butt,
            gapSize = 0.dp,
        )
        Text(
            text = "$value%",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

/** 10 dp of a 96 dp ring, as in the design. */
private const val RING_STROKE_FRACTION = 10f / 96f

@PreviewLightDark
@Composable
private fun ProgressRingPreview() {
    RecallTheme {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            ProgressRing(percent = 0)
            ProgressRing(percent = 62)
            ProgressRing(percent = 100)
        }
    }
}
