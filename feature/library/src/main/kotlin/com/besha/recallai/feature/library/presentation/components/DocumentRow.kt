package com.besha.recallai.feature.library.presentation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import com.besha.recallai.core.designsystem.components.DocThumb
import com.besha.recallai.core.designsystem.components.DocumentStatusBadge
import com.besha.recallai.core.designsystem.components.RecallProgressBar
import com.besha.recallai.core.designsystem.components.SkeletonBlock
import com.besha.recallai.core.designsystem.theme.PillShape
import com.besha.recallai.core.designsystem.theme.RecallTheme
import com.besha.recallai.core.model.DocumentStatus
import com.besha.recallai.feature.library.R
import com.besha.recallai.feature.library.domain.RelativeTime
import com.besha.recallai.feature.library.presentation.DocumentUi
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale
import com.besha.recallai.core.designsystem.R as DesignSystemR

/** A Library card (`.card.row` in Main.html). Not clickable until Detail exists (M3/M4). */
@Composable
internal fun DocumentRow(
    document: DocumentUi,
    modifier: Modifier = Modifier,
) {
    LibraryCard(modifier) {
        DocThumb(label = stringResource(DesignSystemR.string.doc_type_pdf))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = document.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = documentMeta(document.pageCount, document.addedAt),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                DocumentStatusBadge(document.status)
                document.progress?.let { progress ->
                    RecallProgressBar(progress = progress, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

/** Skeleton version of [DocumentRow] (LibraryLoading.html). */
@Composable
internal fun DocumentRowSkeleton(
    titleWidthFraction: Float,
    metaWidthFraction: Float,
    modifier: Modifier = Modifier,
) {
    LibraryCard(modifier, verticalAlignment = Alignment.CenterVertically) {
        SkeletonBlock(Modifier.size(52.dp, 68.dp), shape = MaterialTheme.shapes.small)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SkeletonBlock(Modifier.fillMaxWidth(titleWidthFraction).height(16.dp))
            SkeletonBlock(Modifier.fillMaxWidth(metaWidthFraction).height(12.dp))
            SkeletonBlock(Modifier.fillMaxWidth(0.3f).height(24.dp), shape = PillShape)
        }
    }
}

@Composable
private fun LibraryCard(
    modifier: Modifier = Modifier,
    verticalAlignment: Alignment.Vertical = Alignment.Top,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = verticalAlignment,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            content = content,
        )
    }
}

/** "48 pages · Just now", or just the time when the page count is unknown. */
@Composable
private fun documentMeta(pageCount: Int?, addedAt: RelativeTime): String {
    val time = relativeTimeText(addedAt)
    if (pageCount == null) return time
    val pages = pluralStringResource(R.plurals.page_count, pageCount, pageCount)
    return stringResource(R.string.meta_separator, pages, time)
}

@Composable
internal fun relativeTimeText(time: RelativeTime): String = when (time) {
    RelativeTime.JustNow -> stringResource(R.string.time_just_now)
    is RelativeTime.MinutesAgo -> pluralStringResource(R.plurals.time_minutes_ago, time.minutes, time.minutes)
    is RelativeTime.HoursAgo -> pluralStringResource(R.plurals.time_hours_ago, time.hours, time.hours)
    RelativeTime.Yesterday -> stringResource(R.string.time_yesterday)
    is RelativeTime.ThisWeek -> time.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault())
    is RelativeTime.OnDate -> time.date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
}

@PreviewLightDark
@Composable
private fun DocumentRowPreview() {
    RecallTheme {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            DocumentRow(
                DocumentUi("1", "Learning Science — Ch. 3–6", 48, RelativeTime.JustNow, DocumentStatus.UPLOADING, 0.62f),
            )
            DocumentRow(
                DocumentUi("2", "Q3 Product Strategy", 22, RelativeTime.Yesterday, DocumentStatus.READY, null),
            )
            DocumentRow(
                DocumentUi("3", "Annual Report 2025", null, RelativeTime.HoursAgo(3), DocumentStatus.FAILED, null),
            )
            DocumentRowSkeleton(titleWidthFraction = 0.8f, metaWidthFraction = 0.4f)
        }
    }
}
