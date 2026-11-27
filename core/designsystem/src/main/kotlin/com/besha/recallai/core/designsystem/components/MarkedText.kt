package com.besha.recallai.core.designsystem.components

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.besha.recallai.core.designsystem.theme.RecallTheme
import com.besha.recallai.core.designsystem.theme.SerifBodyStyle
import com.besha.recallai.core.model.MarkedSegment

/**
 * Text whose `[n]` markers are drawn as [NumberBubble]s (summaries in M4, chat answers in M6).
 * [trailing] is appended after the text, e.g. the blinking caret of a streaming answer.
 */
@Composable
fun MarkedText(
    segments: List<MarkedSegment>,
    modifier: Modifier = Modifier,
    style: TextStyle = SerifBodyStyle,
    color: Color = MaterialTheme.colorScheme.onSurface,
    trailing: AnnotatedString? = null,
) {
    val numbers = remember(segments) {
        segments.filterIsInstance<MarkedSegment.Marker>().map { it.number }.distinct()
    }
    val text = remember(segments, trailing) {
        buildAnnotatedString {
            segments.forEach { segment ->
                when (segment) {
                    is MarkedSegment.Text -> append(segment.text)
                    // The alternate text keeps "[1]" for screen readers and copy.
                    is MarkedSegment.Marker -> appendInlineContent(markerId(segment.number), "[${segment.number}]")
                }
            }
            if (trailing != null) append(trailing)
        }
    }
    val inlineContent = numbers.associate { number ->
        markerId(number) to InlineTextContent(
            Placeholder(width = 1.6.em, height = 1.4.em, placeholderVerticalAlign = PlaceholderVerticalAlign.TextCenter),
        ) {
            NumberBubble(number = number, modifier = Modifier.fillMaxSize().padding(horizontal = 2.dp))
        }
    }
    Text(
        text = text,
        inlineContent = inlineContent,
        style = style,
        color = color,
        modifier = modifier,
    )
}

private fun markerId(number: Int) = "marker-$number"

@PreviewLightDark
@Composable
private fun MarkedTextPreview() {
    RecallTheme {
        MarkedText(
            segments = listOf(
                MarkedSegment.Text("Sleep helps memory"),
                MarkedSegment.Marker(1),
                MarkedSegment.Text(", and reviews work best when spaced"),
                MarkedSegment.Marker(2),
                MarkedSegment.Text("."),
            ),
        )
    }
}
