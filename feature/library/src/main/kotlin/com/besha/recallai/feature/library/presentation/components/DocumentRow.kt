package com.besha.recallai.feature.library.presentation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import com.besha.recallai.core.designsystem.components.DocThumb
import com.besha.recallai.core.designsystem.components.DocumentStatusBadge
import com.besha.recallai.core.designsystem.components.RecallProgressBar
import com.besha.recallai.core.designsystem.components.SkeletonBlock
import com.besha.recallai.core.designsystem.theme.PillShape
import com.besha.recallai.core.designsystem.theme.RecallIcons
import com.besha.recallai.core.designsystem.theme.RecallTheme
import com.besha.recallai.core.designsystem.util.UiText
import com.besha.recallai.core.model.DocumentStatus
import com.besha.recallai.feature.library.R
import com.besha.recallai.feature.library.domain.RelativeTime
import com.besha.recallai.feature.library.presentation.DocumentUi
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale
import com.besha.recallai.core.designsystem.R as DesignSystemR

/**
 * A Library card (`.card.row` in Main.html / LibraryProcessing.html). Opens the document on click.
 * Failed documents get a red border and thumb and a Retry button ("Needs attention").
 */
@Composable
internal fun DocumentRow(
    document: DocumentUi,
    onClick: () -> Unit,
    onRetryClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isFailed = document.status == DocumentStatus.FAILED
    val colors = MaterialTheme.colorScheme
    LibraryCard(
        modifier = modifier,
        onClick = onClick,
        borderColor = if (isFailed) colors.error else colors.outlineVariant,
        verticalAlignment = if (isFailed) Alignment.CenterVertically else Alignment.Top,
    ) {
        DocThumb(label = stringResource(DesignSystemR.string.doc_type_pdf), isError = isFailed)
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = document.title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = document.statusLine?.asString() ?: documentMeta(document.pageCount, document.addedAt),
                style = MaterialTheme.typography.bodySmall,
                color = colors.outline,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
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
        if (isFailed) {
            RetryButton(title = document.title, isRetrying = document.isRetrying, onClick = onRetryClick)
        }
    }
}

/** The small tonal Retry button of a failed row (`.btn.btns.btnt`). */
@Composable
private fun RetryButton(title: String, isRetrying: Boolean, onClick: () -> Unit) {
    val description = stringResource(R.string.cd_retry_document, title)
    FilledTonalButton(
        onClick = onClick,
        enabled = !isRetrying,
        shape = PillShape,
        contentPadding = PaddingValues(horizontal = 16.dp),
        modifier = Modifier
            .height(40.dp)
            .semantics { contentDescription = description },
    ) {
        if (isRetrying) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = LocalContentColor.current,
            )
        } else {
            Icon(RecallIcons.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(6.dp))
        Text(text = stringResource(DesignSystemR.string.action_retry), style = MaterialTheme.typography.labelLarge)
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
    onClick: (() -> Unit)? = null,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    verticalAlignment: Alignment.Vertical = Alignment.Top,
    content: @Composable RowScope.() -> Unit,
) {
    val shape = MaterialTheme.shapes.large
    val colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    val border = BorderStroke(1.dp, borderColor)
    val row: @Composable () -> Unit = {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = verticalAlignment,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            content = content,
        )
    }
    if (onClick != null) {
        Card(onClick = onClick, modifier = modifier.fillMaxWidth(), shape = shape, colors = colors, border = border) {
            row()
        }
    } else {
        Card(modifier = modifier.fillMaxWidth(), shape = shape, colors = colors, border = border) { row() }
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
                DocumentUi(
                    id = "1",
                    title = "Biochemistry Ch. 4 — Enzymes",
                    pageCount = 41,
                    addedAt = RelativeTime.JustNow,
                    status = DocumentStatus.EXTRACTING,
                    progress = 0.22f,
                    statusLine = UiText.DynamicString("Extracting text · page 9 of 41"),
                ),
                onClick = {},
                onRetryClick = {},
            )
            DocumentRow(
                DocumentUi("2", "Q3 Product Strategy", 22, RelativeTime.Yesterday, DocumentStatus.READY, null),
                onClick = {},
                onRetryClick = {},
            )
            DocumentRow(
                DocumentUi(
                    id = "3",
                    title = "Annual Report 2025",
                    pageCount = null,
                    addedAt = RelativeTime.HoursAgo(3),
                    status = DocumentStatus.FAILED,
                    progress = null,
                    statusLine = UiText.DynamicString("Password-protected"),
                ),
                onClick = {},
                onRetryClick = {},
            )
            DocumentRowSkeleton(titleWidthFraction = 0.8f, metaWidthFraction = 0.4f)
        }
    }
}
