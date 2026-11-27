package com.besha.recallai.feature.viewer.presentation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.besha.recallai.core.designsystem.components.DocThumb
import com.besha.recallai.core.designsystem.components.NumberBubble
import com.besha.recallai.core.designsystem.components.RecallButton
import com.besha.recallai.core.designsystem.components.RecallButtonStyle
import com.besha.recallai.core.designsystem.theme.RecallIcons
import com.besha.recallai.core.designsystem.theme.RecallTheme
import com.besha.recallai.core.designsystem.theme.SerifSnippetStyle
import com.besha.recallai.core.designsystem.util.UiText
import com.besha.recallai.feature.viewer.R
import com.besha.recallai.feature.viewer.presentation.components.PdfPageView
import java.util.Locale

@Composable
internal fun ViewerRoot(
    onBack: () -> Unit,
    onOpenDetails: (documentId: String) -> Unit,
    viewModel: ViewerViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ViewerScreen(
        state = state,
        onAction = viewModel::onAction,
        onBack = onBack,
        onOpenDetails = { onOpenDetails(state.documentId) },
    )
}

/** Viewer.html: top bar, the page with the highlight, page controls, and the "Cited in your answer" card. */
@Composable
internal fun ViewerScreen(
    state: ViewerState,
    onAction: (ViewerAction) -> Unit,
    onBack: () -> Unit,
    onOpenDetails: () -> Unit,
) {
    var zoomResetKey by rememberSaveable { mutableIntStateOf(0) }
    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        // :app pads (and consumes) the system bars around every screen.
        Column(Modifier.fillMaxSize()) {
            ViewerTopBar(state, onBack, onResetZoom = { zoomResetKey++ }, onOpenDetails = onOpenDetails)
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                when (val file = state.file) {
                    ViewerFile.Loading -> Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator()
                        Text(
                            stringResource(R.string.downloading),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    is ViewerFile.Error -> ViewerError(file.message, file.canRetry) { onAction(ViewerAction.OnRetry) }
                    is ViewerFile.Ready -> PdfPageView(
                        path = file.path,
                        page = state.currentPage,
                        highlights = if (state.isOnCitedPage) state.highlights else emptyList(),
                        zoomResetKey = zoomResetKey,
                        onOpened = { onAction(ViewerAction.OnFileOpened(it)) },
                        onUnreadable = { onAction(ViewerAction.OnFileUnreadable) },
                        contentDescription = stringResource(R.string.cd_page_image, state.currentPage),
                    )
                }
            }
            if (state.file is ViewerFile.Ready) PageControls(state, onAction)
            if (state.quote != null) CitationCard(state, onAction, onBack)
        }
    }
}

@Composable
private fun ViewerTopBar(state: ViewerState, onBack: () -> Unit, onResetZoom: () -> Unit, onOpenDetails: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack, modifier = Modifier.size(44.dp)) {
            Icon(RecallIcons.Back, contentDescription = stringResource(R.string.cd_back))
        }
        Column(
            Modifier
                .weight(1f)
                .padding(horizontal = 4.dp),
        ) {
            Text(
                text = state.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = state.pageCount?.let { stringResource(R.string.page_of, state.currentPage, it) }
                    ?: stringResource(R.string.page_only, state.currentPage),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = onResetZoom, modifier = Modifier.size(44.dp)) {
            Icon(RecallIcons.Zoom, contentDescription = stringResource(R.string.cd_reset_zoom))
        }
        IconButton(onClick = onOpenDetails, modifier = Modifier.size(44.dp)) {
            Icon(RecallIcons.OpenExternal, contentDescription = stringResource(R.string.cd_open_details))
        }
    }
}

@Composable
private fun PageControls(state: ViewerState, onAction: (ViewerAction) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = { onAction(ViewerAction.OnPreviousPage) },
            enabled = state.canGoBack,
            modifier = Modifier.size(44.dp),
        ) {
            Icon(RecallIcons.Back, contentDescription = stringResource(R.string.cd_previous_page), modifier = Modifier.size(20.dp))
        }
        Text(
            text = state.pageCount?.let { stringResource(R.string.page_counter, state.currentPage, it) }
                ?: state.currentPage.toString(),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 12.dp),
        )
        IconButton(
            onClick = { onAction(ViewerAction.OnNextPage) },
            enabled = state.canGoForward,
            modifier = Modifier.size(44.dp),
        ) {
            Icon(RecallIcons.ChevronRight, contentDescription = stringResource(R.string.cd_next_page), modifier = Modifier.size(20.dp))
        }
    }
}

/** The bottom card: which source this is, the quote, and the way back. */
@Composable
private fun CitationCard(state: ViewerState, onAction: (ViewerAction) -> Unit, onBack: () -> Unit) {
    val isCitation = state.citationNumber > 0
    Surface(
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(RecallIcons.Spark, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                Text(
                    text = stringResource(if (isCitation) R.string.cited_label else R.string.search_label)
                        .uppercase(Locale.getDefault()),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                if (isCitation) NumberBubble(number = state.citationNumber)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DocThumb(label = stringResource(R.string.doc_thumb_label), width = 36.dp, height = 46.dp, cornerRadius = 8.dp)
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.cited_title, state.title, state.citedPage),
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (state.question != null) {
                        Text(
                            text = stringResource(R.string.cited_for, state.question),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Text(
                text = state.quote.orEmpty(),
                style = SerifSnippetStyle,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
            if (!state.isOnCitedPage) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.not_on_cited_page, state.citedPage),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { onAction(ViewerAction.OnGoToCitedPage) }) {
                        Text(stringResource(R.string.go_to_cited_page, state.citedPage), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            RecallButton(
                text = stringResource(if (isCitation) R.string.back_to_answer else R.string.back_to_results),
                onClick = onBack,
                height = 44.dp,
            )
        }
    }
}

@Composable
private fun ViewerError(message: UiText, canRetry: Boolean, onRetry: () -> Unit) {
    Column(
        modifier = Modifier.padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            stringResource(R.string.viewer_error_title),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
        )
        Text(
            message.asString(),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 300.dp),
        )
        if (canRetry) {
            RecallButton(
                text = stringResource(R.string.try_again),
                onClick = onRetry,
                style = RecallButtonStyle.Tonal,
                leadingIcon = RecallIcons.Refresh,
                height = 44.dp,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

@PreviewLightDark
@Composable
private fun ViewerErrorPreview() {
    RecallTheme {
        ViewerScreen(
            state = ViewerState(
                title = "Learning_Science.pdf",
                file = ViewerFile.Error(UiText.StringResource(R.string.viewer_error_deleted), canRetry = false),
                pageCount = 48,
                currentPage = 12,
                citedPage = 12,
                quote = "Reviews are most effective when they are scheduled just as recall begins to fade.",
                citationNumber = 1,
                question = "How far apart should I space my review sessions?",
            ),
            onAction = {},
            onBack = {},
            onOpenDetails = {},
        )
    }
}
