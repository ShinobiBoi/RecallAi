package com.besha.recallai.feature.onboarding.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.besha.recallai.core.designsystem.R as DesignSystemR
import com.besha.recallai.feature.onboarding.R
import com.besha.recallai.core.designsystem.components.CitationChip
import com.besha.recallai.core.designsystem.components.DocThumb
import com.besha.recallai.core.designsystem.components.StatusBadge
import com.besha.recallai.core.designsystem.theme.RecallIcons
import com.besha.recallai.core.designsystem.theme.RecallTheme
import com.besha.recallai.core.designsystem.theme.SerifBodyStyle

private val PanelShape = RoundedCornerShape(32.dp)
private val CardShape = RoundedCornerShape(20.dp)

/** The 380dp tonal panel every onboarding page draws its illustration in (`.tonal`, radius 32). */
@Composable
internal fun IllustrationPanel(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(380.dp)
            .clip(PanelShape)
            .background(MaterialTheme.colorScheme.surfaceContainer),
        content = content,
    )
}

/** Page 1: three tilted "Ready" document cards. */
@Composable
internal fun LibraryIllustration(modifier: Modifier = Modifier) {
    IllustrationPanel(modifier) {
        ReadyDocCard(
            title = stringResource(R.string.onboarding_sample_doc_1),
            muted = false,
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset(x = 24.dp, y = 36.dp)
                .rotate(-5f),
        )
        ReadyDocCard(
            title = stringResource(R.string.onboarding_sample_doc_2),
            muted = true,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = (-20).dp, y = 138.dp)
                .rotate(4f),
        )
        ReadyDocCard(
            title = stringResource(R.string.onboarding_sample_doc_3),
            muted = true,
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset(x = 36.dp, y = 246.dp)
                .rotate(-2f),
        )
    }
}

/** Page 2: a question, a grounded answer and its page citation. */
@Composable
internal fun AnswerIllustration(modifier: Modifier = Modifier) {
    IllustrationPanel(modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        ) {
            Text(
                text = stringResource(R.string.onboarding_sample_question),
                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                color = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .align(Alignment.End)
                    .widthIn(max = 300.dp)
                    .background(
                        MaterialTheme.colorScheme.primary,
                        RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomEnd = 6.dp, bottomStart = 22.dp),
                    )
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            )
            ElevatedCard(
                shape = RoundedCornerShape(topStart = 6.dp, topEnd = 22.dp, bottomEnd = 22.dp, bottomStart = 22.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = stringResource(R.string.onboarding_sample_answer),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    CitationChip(text = stringResource(R.string.onboarding_sample_citation))
                }
            }
            Text(
                text = stringResource(R.string.onboarding_answer_caption),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/**
 * Page 3: semantic search. Same layout as the design's page 3 (a tilted card under a control row),
 * re-themed from flashcards (out of MVP scope) to search by meaning.
 */
@Composable
internal fun SearchIllustration(modifier: Modifier = Modifier) {
    IllustrationPanel(modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically),
        ) {
            Row(
                modifier = Modifier
                    .width(270.dp)
                    .height(44.dp)
                    .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(22.dp))
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = RecallIcons.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = stringResource(R.string.onboarding_sample_query),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            ElevatedCard(
                shape = CardShape,
                modifier = Modifier
                    .width(270.dp)
                    .height(190.dp)
                    .rotate(-2f),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(22.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.onboarding_top_match).uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = stringResource(R.string.onboarding_sample_passage),
                        style = SerifBodyStyle.copy(fontSize = 21.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.onboarding_sample_passage_source),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outline,
                    )
                }
            }
        }
    }
}

@Composable
private fun ReadyDocCard(title: String, muted: Boolean, modifier: Modifier = Modifier) {
    ElevatedCard(shape = CardShape, modifier = modifier.width(236.dp)) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DocThumb(
                label = stringResource(DesignSystemR.string.doc_type_pdf),
                width = 40.dp,
                height = 52.dp,
                cornerRadius = 10.dp,
                muted = muted,
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                StatusBadge(
                    text = stringResource(DesignSystemR.string.status_ready),
                    containerColor = RecallTheme.extendedColors.readyContainer,
                    contentColor = RecallTheme.extendedColors.ready,
                )
            }
        }
    }
}

/** Surface card with the design's 1dp outline and soft shadow (`.card`). */
@Composable
private fun ElevatedCard(
    shape: Shape,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .shadow(
                elevation = 8.dp,
                shape = shape,
                ambientColor = RecallTheme.extendedColors.shadow,
                spotColor = RecallTheme.extendedColors.shadow,
            )
            .background(MaterialTheme.colorScheme.surface, shape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape),
        content = content,
    )
}

@PreviewLightDark
@Composable
private fun IllustrationsPreview() {
    RecallTheme {
        Column(
            Modifier
                .background(MaterialTheme.colorScheme.background)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            LibraryIllustration()
            AnswerIllustration()
            SearchIllustration()
            Spacer(Modifier.height(8.dp))
        }
    }
}
