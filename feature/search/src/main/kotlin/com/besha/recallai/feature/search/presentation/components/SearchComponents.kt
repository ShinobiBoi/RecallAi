package com.besha.recallai.feature.search.presentation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.besha.recallai.core.designsystem.components.CitationChip
import com.besha.recallai.core.designsystem.components.DocThumb
import com.besha.recallai.core.designsystem.theme.PillShape
import com.besha.recallai.core.designsystem.theme.RecallIcons
import com.besha.recallai.core.designsystem.theme.RecallTheme
import com.besha.recallai.core.designsystem.theme.SerifSnippetStyle
import com.besha.recallai.feature.search.R
import com.besha.recallai.feature.search.presentation.SearchPassageUi

/**
 * Search bar pill (`.search`). Focused: surface fill with an accent border, like the design's active field.
 * [showLeadingIcon] is off in the results header, where the back button sits before the field.
 */
@Composable
internal fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
    showLeadingIcon: Boolean = true,
    height: Dp = 52.dp,
) {
    val colors = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    BasicTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier,
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
        cursorBrush = SolidColor(colors.primary),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch() }),
        interactionSource = interactionSource,
        decorationBox = { innerTextField ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(height)
                    .background(if (isFocused) colors.surface else colors.surfaceContainerHigh, PillShape)
                    .border(
                        BorderStroke(1.5.dp, if (isFocused) colors.primary else colors.surfaceContainerHigh),
                        PillShape,
                    )
                    .padding(start = if (showLeadingIcon) 18.dp else 16.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (showLeadingIcon) {
                    Icon(
                        imageVector = RecallIcons.Search,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            text = stringResource(R.string.search_hint),
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    innerTextField()
                }
                if (query.isNotEmpty()) {
                    IconButton(onClick = onClear, modifier = Modifier.size(44.dp)) {
                        Icon(
                            imageVector = RecallIcons.Close,
                            contentDescription = stringResource(R.string.cd_clear_query),
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                } else {
                    Spacer(Modifier.width(12.dp))
                }
            }
        },
    )
}

/** One recent search: clock, query, remove button. */
@Composable
internal fun RecentSearchRow(
    query: String,
    onClick: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .padding(start = 20.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(
            imageVector = RecallIcons.Clock,
            contentDescription = null,
            tint = colors.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = query,
            style = MaterialTheme.typography.bodyLarge,
            color = colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onRemove, modifier = Modifier.size(44.dp)) {
            Icon(
                imageVector = RecallIcons.Close,
                contentDescription = stringResource(R.string.cd_remove_recent, query),
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

/** Document line above its passages: small thumb, title, "3 matches". */
@Composable
internal fun ResultGroupHeader(
    title: String,
    matchCount: Int,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        DocThumb(
            label = stringResource(R.string.doc_thumb_label),
            width = 32.dp,
            height = 40.dp,
            cornerRadius = 8.dp,
        )
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = pluralStringResource(R.plurals.results_matches, matchCount, matchCount),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** One matching passage: serif snippet with highlighted words, page chip, similarity meter and match %. */
@Composable
internal fun PassageCard(
    passage: SearchPassageUi,
    documentTitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val highlight = RecallTheme.extendedColors.highlight
    val snippet = remember(passage.snippet, passage.highlights, highlight) {
        highlightedSnippet(passage.snippet, passage.highlights, SpanStyle(background = highlight))
    }
    val description = stringResource(R.string.cd_result, documentTitle, passage.page, passage.matchPercent)
    Card(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { contentDescription = description },
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = colors.surface),
        border = BorderStroke(1.dp, colors.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = snippet,
                style = SerifSnippetStyle,
                color = colors.onSurface,
                modifier = Modifier.clearAndSetSemantics { },
            )
            Row(
                modifier = Modifier.clearAndSetSemantics { },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CitationChip(
                    text = stringResource(R.string.result_page, passage.page),
                    leadingIcon = null,
                    height = 26.dp,
                )
                Spacer(Modifier.weight(1f))
                SimilarityMeter(filledBars = passage.filledBars)
                Text(
                    text = stringResource(R.string.result_match, passage.matchPercent),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurfaceVariant,
                )
            }
        }
    }
}

/** Five rising bars (`.sim`); [filledBars] of them in the accent colour. */
@Composable
internal fun SimilarityMeter(filledBars: Int, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.height(18.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        repeat(5) { index ->
            Box(
                Modifier
                    .size(width = 4.dp, height = (6 + index * 3).dp)
                    .background(
                        color = if (index < filledBars) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        },
                        shape = RoundedCornerShape(2.dp),
                    ),
            )
        }
    }
}

internal fun highlightedSnippet(text: String, highlights: List<IntRange>, style: SpanStyle): AnnotatedString =
    buildAnnotatedString {
        append(text)
        highlights
            .filter { it.first >= 0 && it.last < text.length && !it.isEmpty() }
            .forEach { addStyle(style, it.first, it.last + 1) }
    }

@PreviewLightDark
@Composable
private fun SearchComponentsPreview() {
    RecallTheme {
        Column(
            Modifier
                .background(MaterialTheme.colorScheme.background)
                .padding(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SearchField(query = "", onQueryChange = {}, onSearch = {}, onClear = {}, modifier = Modifier.padding(horizontal = 20.dp))
            RecentSearchRow(query = "how to remember things longer", onClick = {}, onRemove = {})
            Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ResultGroupHeader(title = "Learning_Science.pdf", matchCount = 2)
                PassageCard(
                    passage = PreviewPassage,
                    documentTitle = "Learning_Science.pdf",
                    onClick = {},
                )
            }
        }
    }
}

internal val PreviewPassage = SearchPassageUi(
    chunkId = "c1",
    documentId = "d1",
    page = 12,
    snippet = "…reviews are most effective when they are scheduled just as recall begins to fade; a good rule of " +
        "thumb is a gap of ten to twenty percent…",
    highlights = listOf(61..66),
    matchPercent = 78,
    filledBars = 3,
)
