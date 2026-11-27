package com.besha.recallai.feature.detail.presentation.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import com.besha.recallai.core.designsystem.components.CitationChip
import com.besha.recallai.core.designsystem.components.MarkedText
import com.besha.recallai.core.designsystem.components.NumberBubble
import com.besha.recallai.core.designsystem.components.RecallButton
import com.besha.recallai.core.designsystem.components.RecallButtonStyle
import com.besha.recallai.core.designsystem.components.SkeletonBlock
import com.besha.recallai.core.designsystem.theme.PillShape
import com.besha.recallai.core.designsystem.theme.RecallIcons
import com.besha.recallai.core.designsystem.theme.RecallTheme
import com.besha.recallai.core.model.KeyPoint
import com.besha.recallai.core.model.MarkedSegment
import com.besha.recallai.feature.detail.R
import com.besha.recallai.feature.detail.presentation.SummaryUi

/** The Summary tab body below the header (DetailSummary.html, without tags and "Ask about this document"). */
@Composable
internal fun SummarySection(
    summary: SummaryUi,
    isRequesting: Boolean,
    onGenerate: () -> Unit,
    onPageClick: (page: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(20.dp)) {
        when (summary) {
            SummaryUi.Writing -> WritingSummary()
            SummaryUi.Missing -> SummaryNotice(
                title = stringResource(R.string.summary_missing_title),
                body = stringResource(R.string.summary_missing_body),
                action = stringResource(R.string.action_generate_summary),
                isRequesting = isRequesting,
                onAction = onGenerate,
            )
            SummaryUi.Failed -> SummaryNotice(
                title = stringResource(R.string.summary_failed_title),
                body = stringResource(R.string.summary_failed_body),
                action = stringResource(R.string.action_try_again),
                isRequesting = isRequesting,
                onAction = onGenerate,
            )
            is SummaryUi.Ready -> {
                SummaryText(summary.segments)
                KeyPoints(summary.keyPoints, onPageClick)
            }
        }
    }
}

@Composable
private fun SummaryLabel() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(
            imageVector = RecallIcons.Spark,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = stringResource(R.string.summary_label).uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

/** Serif summary text with `[n]` markers drawn as number bubbles. */
@Composable
private fun SummaryText(segments: List<MarkedSegment>) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SummaryLabel()
        MarkedText(segments = segments)
    }
}

/** Numbered like the markers. The page chip opens the viewer at that page (M6). */
@Composable
private fun KeyPoints(points: List<KeyPoint>, onPageClick: (page: Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = stringResource(R.string.key_points_label).uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.outline,
        )
        points.forEachIndexed { index, point ->
            val pageDescription = stringResource(R.string.cd_page, point.page)
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                NumberBubble(number = index + 1)
                Text(
                    text = point.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                CitationChip(
                    text = stringResource(R.string.page_chip, point.page),
                    leadingIcon = null,
                    height = 24.dp,
                    modifier = Modifier
                        .clip(PillShape)
                        .clickable(role = Role.Button) { onPageClick(point.page) }
                        .semantics { contentDescription = pageDescription },
                )
            }
        }
    }
}

@Composable
private fun WritingSummary() {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SummaryLabel()
        Text(
            text = stringResource(R.string.summary_writing),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        listOf(1f, 0.94f, 0.86f, 0.6f).forEach { fraction ->
            SkeletonBlock(
                Modifier
                    .fillMaxWidth(fraction)
                    .height(14.dp),
            )
        }
    }
}

@Composable
private fun SummaryNotice(
    title: String,
    body: String,
    action: String,
    isRequesting: Boolean,
    onAction: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SummaryLabel()
        Text(text = title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        Text(text = body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        RecallButton(
            text = action,
            onClick = onAction,
            isLoading = isRequesting,
            style = RecallButtonStyle.Tonal,
            leadingIcon = RecallIcons.Spark,
            height = 48.dp,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

internal val PreviewSummary = SummaryUi.Ready(
    segments = listOf(
        MarkedSegment.Text("Lasting learning comes from effortful retrieval spread across time. Spacing sessions slows forgetting"),
        MarkedSegment.Marker(1),
        MarkedSegment.Text(", and testing yourself beats rereading"),
        MarkedSegment.Marker(2),
        MarkedSegment.Text(". Sleep then consolidates what was practised"),
        MarkedSegment.Marker(3),
        MarkedSegment.Text("."),
    ),
    keyPoints = listOf(
        KeyPoint("Spacing study sessions slows forgetting more than massing them.", 12),
        KeyPoint("Retrieval practice beats rereading for long-term retention.", 14),
        KeyPoint("Sleep after learning consolidates new memories.", 31),
    ),
)

@PreviewLightDark
@Composable
private fun SummarySectionPreview() {
    RecallTheme {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(32.dp)) {
            SummarySection(PreviewSummary, isRequesting = false, onGenerate = {}, onPageClick = {})
            SummarySection(SummaryUi.Writing, isRequesting = false, onGenerate = {}, onPageClick = {})
            SummarySection(SummaryUi.Missing, isRequesting = false, onGenerate = {}, onPageClick = {})
            SummarySection(SummaryUi.Failed, isRequesting = true, onGenerate = {}, onPageClick = {})
        }
    }
}
