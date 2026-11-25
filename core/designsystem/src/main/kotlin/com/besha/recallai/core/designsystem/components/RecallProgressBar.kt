package com.besha.recallai.core.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import com.besha.recallai.core.designsystem.theme.RecallTheme

/**
 * The design's `.bar`: a 6 dp rounded track in `surfaceContainerHighest`.
 * [progress] is 0f–1f. Defaults to the processing amber (`.bar.am2`).
 */
@Composable
fun RecallProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = RecallTheme.extendedColors.processing,
) {
    LinearProgressIndicator(
        progress = { progress.coerceIn(0f, 1f) },
        modifier = modifier.height(6.dp),
        color = color,
        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        strokeCap = StrokeCap.Round,
        gapSize = 0.dp,
        drawStopIndicator = {},
    )
}

@PreviewLightDark
@Composable
private fun RecallProgressBarPreview() {
    RecallTheme {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            RecallProgressBar(progress = 0f, modifier = Modifier.fillMaxWidth())
            RecallProgressBar(progress = 0.62f, modifier = Modifier.fillMaxWidth())
            RecallProgressBar(
                progress = 1f,
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}
