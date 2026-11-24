package com.besha.recallai.feature.onboarding.presentation.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.besha.recallai.core.designsystem.theme.RecallTheme
import com.besha.recallai.feature.onboarding.R

/** Pager dots (`.dot`): 8dp dots, the current one stretches to 24dp in the accent colour. */
@Composable
internal fun PageIndicator(
    pageCount: Int,
    currentPage: Int,
    modifier: Modifier = Modifier,
) {
    val description = stringResource(R.string.cd_page_indicator, currentPage + 1, pageCount)
    Row(
        modifier = modifier.semantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        repeat(pageCount) { index ->
            val selected = index == currentPage
            // Animated values are read in the layout and draw phases, so the dots don't recompose every frame.
            val width = animateDpAsState(if (selected) 24.dp else 8.dp, label = "dotWidth")
            val color = animateColorAsState(
                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                label = "dotColor",
            )
            Box(
                Modifier
                    .layout { measurable, _ ->
                        val w = width.value.roundToPx()
                        val h = 8.dp.roundToPx()
                        val placeable = measurable.measure(Constraints.fixed(w, h))
                        layout(w, h) { placeable.place(0, 0) }
                    }
                    .drawBehind {
                        drawRoundRect(color = color.value, cornerRadius = CornerRadius(4.dp.toPx()))
                    }
            )
        }
    }
}

@PreviewLightDark
@Composable
private fun PageIndicatorPreview() {
    RecallTheme {
        Column(
            Modifier
                .background(MaterialTheme.colorScheme.background)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            (0 until 3).forEach { PageIndicator(pageCount = 3, currentPage = it) }
        }
    }
}
