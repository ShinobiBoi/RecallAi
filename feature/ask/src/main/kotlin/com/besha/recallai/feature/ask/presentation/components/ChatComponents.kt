package com.besha.recallai.feature.ask.presentation.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import com.besha.recallai.core.designsystem.components.MarkedText
import com.besha.recallai.core.designsystem.components.NumberBubble
import com.besha.recallai.core.designsystem.components.RecallButton
import com.besha.recallai.core.designsystem.components.RecallButtonStyle
import com.besha.recallai.core.designsystem.components.SkeletonBlock
import com.besha.recallai.core.designsystem.theme.PillShape
import com.besha.recallai.core.designsystem.theme.RecallIcons
import com.besha.recallai.core.designsystem.theme.RecallTheme
import com.besha.recallai.core.model.MarkedSegment
import com.besha.recallai.feature.ask.R
import com.besha.recallai.feature.ask.presentation.ChatItemUi
import com.besha.recallai.feature.ask.presentation.CitationUi
import android.content.ClipData
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

private val UserBubbleShape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomEnd = 6.dp, bottomStart = 22.dp)
private val AssistantShape = RoundedCornerShape(topStart = 6.dp, topEnd = 22.dp, bottomEnd = 22.dp, bottomStart = 22.dp)

/** Scope chip in the Ask header (`.chip.on`): icon, scope name, down chevron. */
@Composable
internal fun ScopeChip(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val description = stringResource(R.string.cd_scope, label)
    Row(
        modifier = modifier
            .heightIn(min = 36.dp)
            .widthIn(max = 220.dp)
            .clip(MaterialTheme.shapes.small)
            .background(colors.primaryContainer)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = description }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, contentDescription = null, tint = colors.onPrimaryContainer, modifier = Modifier.size(16.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = colors.onPrimaryContainer,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        Icon(RecallIcons.ChevronDown, contentDescription = null, tint = colors.onPrimaryContainer, modifier = Modifier.size(16.dp))
    }
}

/** The user's question (`.bu`), right-aligned. */
@Composable
internal fun QuestionBubble(text: String, modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .widthIn(max = 300.dp)
                .background(MaterialTheme.colorScheme.primary, UserBubbleShape)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        )
    }
}

/** Recall's side (`.ba`): a bordered card. */
@Composable
private fun AssistantCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface, AssistantShape)
            .border(BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), AssistantShape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) { content() }
}

@Composable
private fun RecallLabel(trailing: @Composable (() -> Unit)? = null) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(RecallIcons.Spark, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
        Text(
            text = stringResource(R.string.recall_label).uppercase(Locale.getDefault()),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f),
        )
        trailing?.invoke()
    }
}

@Composable
internal fun AnswerCard(
    answer: ChatItemUi.Answer,
    onCitationClick: (CitationUi) -> Unit,
    modifier: Modifier = Modifier,
) {
    AssistantCard(modifier) {
        RecallLabel { CopyButton(answer) }
        MarkedText(segments = answer.segments, style = MaterialTheme.typography.bodyLarge)
        if (answer.citations.isNotEmpty()) Sources(answer.citations, onCitationClick)
    }
}

/**
 * Copies the answer and its sources ("[1] file, p.12"), so the markers still mean something when pasted.
 * The icon turns into a check mark for 2 seconds as confirmation.
 */
@Composable
private fun CopyButton(answer: ChatItemUi.Answer) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var copied by remember(answer.key) { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(2_000)
            copied = false
        }
    }
    val sourcesLabel = stringResource(R.string.copy_sources_label)
    val sourceLines = answer.citations.map { stringResource(R.string.copy_source_line, it.n, it.documentTitle, it.page) }
    val label = stringResource(R.string.recall_label)
    IconButton(
        onClick = {
            val text = buildString {
                append(answer.text)
                if (sourceLines.isNotEmpty()) {
                    append("\n\n").append(sourcesLabel)
                    sourceLines.forEach { append('\n').append(it) }
                }
            }
            scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(label, text))) }
            copied = true
        },
        modifier = Modifier.size(36.dp),
    ) {
        Icon(
            imageVector = if (copied) RecallIcons.Check else RecallIcons.Copy,
            contentDescription = stringResource(if (copied) R.string.cd_copied else R.string.cd_copy_answer),
            tint = if (copied) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Sources(citations: List<CitationUi>, onCitationClick: (CitationUi) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionLabel(stringResource(R.string.sources_label))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            citations.forEach { citation -> SourceChip(citation, onClick = { onCitationClick(citation) }) }
        }
    }
}

/** `.cit` with its number: "[1] file · p.12". Opens the viewer. */
@Composable
internal fun SourceChip(citation: CitationUi, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val description = stringResource(R.string.cd_citation, citation.n, citation.documentTitle, citation.page)
    Row(
        modifier = modifier
            .heightIn(min = 36.dp)
            .widthIn(max = 300.dp)
            .clip(PillShape)
            .background(colors.primaryContainer)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = description }
            .padding(start = 6.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        NumberBubble(number = citation.n, size = 22.dp)
        Icon(RecallIcons.File, contentDescription = null, tint = colors.onPrimaryContainer, modifier = Modifier.size(14.dp))
        Text(
            text = stringResource(R.string.citation_label, citation.documentTitle, citation.page),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = colors.onPrimaryContainer,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The answer being written (AskStreaming): "Reading N passages" with dots, text with a caret, source skeletons. */
@Composable
internal fun StreamingCard(item: ChatItemUi.Streaming, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "streaming")
    val pulse by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(600), RepeatMode.Reverse),
        label = "pulse",
    )
    AssistantCard(modifier) {
        RecallLabel {
            Text(
                text = item.sourceCount?.let { pluralStringResource(R.plurals.reading_passages, it, it) }
                    ?: stringResource(R.string.finding_passages),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "•••",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .padding(start = 4.dp)
                    .alpha(pulse),
            )
        }
        if (item.segments.isNotEmpty()) {
            val caretColor = MaterialTheme.colorScheme.primary.copy(alpha = pulse)
            MarkedText(
                segments = item.segments,
                style = MaterialTheme.typography.bodyLarge,
                trailing = buildAnnotatedString { withStyle(SpanStyle(color = caretColor)) { append(" ▍") } },
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionLabel(stringResource(R.string.sources_label))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SkeletonBlock(Modifier.size(width = 140.dp, height = 32.dp), shape = PillShape)
                SkeletonBlock(Modifier.size(width = 110.dp, height = 32.dp), shape = PillShape)
            }
        }
    }
}

/** AskNoAnswer, without "Answer from general knowledge" (M6 decision 2). */
@Composable
internal fun NoAnswerCard(
    documentTitle: String?,
    onSearchEverything: (() -> Unit)?,
    onAddDocument: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AssistantCard(modifier) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(RecallIcons.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.no_answer_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = if (documentTitle != null) {
                        stringResource(R.string.no_answer_body_document, documentTitle)
                    } else {
                        stringResource(R.string.no_answer_body_everything)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        if (onSearchEverything != null) {
            RecallButton(
                text = stringResource(R.string.search_everything),
                onClick = onSearchEverything,
                style = RecallButtonStyle.Tonal,
                leadingIcon = RecallIcons.Library,
                height = 44.dp,
            )
        }
        RecallButton(
            text = stringResource(R.string.add_document),
            onClick = onAddDocument,
            style = RecallButtonStyle.Outlined,
            leadingIcon = RecallIcons.Plus,
            height = 44.dp,
        )
    }
}

@Composable
internal fun FailedCard(onRetry: (() -> Unit)?, modifier: Modifier = Modifier) {
    AssistantCard(modifier) {
        RecallLabel()
        Text(
            text = stringResource(R.string.failed_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = stringResource(R.string.failed_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (onRetry != null) {
            RecallButton(
                text = stringResource(R.string.try_again),
                onClick = onRetry,
                style = RecallButtonStyle.Tonal,
                leadingIcon = RecallIcons.Refresh,
                height = 44.dp,
            )
        }
    }
}

@Composable
internal fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(Locale.getDefault()),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.outline,
        modifier = modifier,
    )
}

@Composable
internal fun NewChatDialog(scopeName: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.new_chat_title)) },
        text = { Text(stringResource(R.string.new_chat_body, scopeName)) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.new_chat_confirm), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
        containerColor = MaterialTheme.colorScheme.surface,
    )
}

@PreviewLightDark
@Composable
private fun ChatComponentsPreview() {
    RecallTheme {
        Column(
            Modifier
                .background(MaterialTheme.colorScheme.background)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ScopeChip(label = "Everything", icon = RecallIcons.Library, onClick = {})
            QuestionBubble("How far apart should I space my review sessions?")
            AnswerCard(answer = PreviewAnswer, onCitationClick = {})
            StreamingCard(
                ChatItemUi.Streaming("s", listOf(MarkedSegment.Text("Across your library, sleep helps"), MarkedSegment.Marker(1)), 6),
            )
            NoAnswerCard(documentTitle = "Learning.pdf", onSearchEverything = {}, onAddDocument = {})
        }
    }
}

internal val PreviewAnswer = ChatItemUi.Answer(
    key = "a",
    text = "Space each review so it lands just as the memory starts to fade [1]. Expanding gaps work better [2].",
    segments = listOf(
        MarkedSegment.Text("Space each review so it lands just as the memory starts to fade"),
        MarkedSegment.Marker(1),
        MarkedSegment.Text(". Expanding gaps work better than equal ones"),
        MarkedSegment.Marker(2),
        MarkedSegment.Text("."),
    ),
    citations = listOf(
        CitationUi(1, "d1", "Learning_Science.pdf", 12, "Reviews are most effective…", "How far apart?"),
        CitationUi(2, "d1", "Learning_Science.pdf", 14, "Expanding intervals…", "How far apart?"),
    ),
)
