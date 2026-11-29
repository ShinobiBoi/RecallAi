package com.besha.recallai.feature.detail.presentation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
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
import com.besha.recallai.core.designsystem.components.CollectionNameDialog
import com.besha.recallai.core.designsystem.components.DocumentStatusBadge
import com.besha.recallai.core.designsystem.components.ProgressRing
import com.besha.recallai.core.designsystem.components.RecallButton
import com.besha.recallai.core.designsystem.components.RecallButtonStyle
import com.besha.recallai.core.designsystem.components.SkeletonBlock
import com.besha.recallai.core.designsystem.components.StageRow
import com.besha.recallai.core.designsystem.components.StageState
import com.besha.recallai.core.designsystem.theme.PillShape
import com.besha.recallai.core.designsystem.theme.RecallIcons
import com.besha.recallai.core.designsystem.theme.RecallTheme
import com.besha.recallai.core.designsystem.util.ObserveAsEvents
import com.besha.recallai.core.designsystem.util.UiText
import com.besha.recallai.core.designsystem.util.toMessageUiText
import com.besha.recallai.core.designsystem.util.toTitleUiText
import com.besha.recallai.core.model.DocumentError
import com.besha.recallai.core.model.DocumentStatus
import com.besha.recallai.feature.detail.R
import com.besha.recallai.feature.detail.presentation.components.AskTab
import com.besha.recallai.feature.detail.presentation.components.DeleteDocumentDialog
import com.besha.recallai.feature.detail.presentation.components.DetailsSection
import com.besha.recallai.feature.detail.presentation.components.DocumentCollectionsSheet
import com.besha.recallai.feature.detail.presentation.components.DocumentHeader
import com.besha.recallai.feature.detail.presentation.components.PreviewInfo
import com.besha.recallai.feature.detail.presentation.components.PreviewSummary
import com.besha.recallai.feature.detail.presentation.components.SummarySection
import kotlinx.coroutines.launch
import com.besha.recallai.core.designsystem.R as DesignSystemR

@Composable
internal fun DetailRoot(
    onBack: () -> Unit,
    onOpenPage: (page: Int) -> Unit,
    onOpenChat: (question: String?) -> Unit,
    viewModel: DetailViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    ObserveAsEvents(viewModel.events) { event ->
        when (event) {
            DetailEvent.DocumentGone -> onBack()
            is DetailEvent.ShowMessage -> scope.launch {
                snackbarHostState.showSnackbar(event.message.asString(context))
            }
        }
    }

    DetailScreen(
        state = state,
        onAction = viewModel::onAction,
        onBack = onBack,
        onOpenPage = onOpenPage,
        onOpenChat = onOpenChat,
        snackbarHostState = snackbarHostState,
    )
}

/** Top bar + one of Loading / Processing / Failed / Ready (Summary and Details tabs). */
@Composable
internal fun DetailScreen(
    state: DetailState,
    onAction: (DetailAction) -> Unit,
    onBack: () -> Unit,
    onOpenPage: (page: Int) -> Unit = {},
    onOpenChat: (question: String?) -> Unit = {},
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { DetailTopBar(title = state.title, onBack = onBack) },
    ) { innerPadding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when (val content = state.content) {
                DetailContent.Loading -> LoadingBody()
                is DetailContent.Processing -> ProcessingBody(content, onKeepBrowsing = onBack)
                is DetailContent.Failed -> FailedBody(
                    content = content,
                    isRetrying = state.isRetrying,
                    isDeleting = state.isDeleting,
                    onRetry = { onAction(DetailAction.OnRetryClick) },
                    onRemove = { onAction(DetailAction.OnDeleteClick) },
                )
                is DetailContent.Ready -> ReadyBody(content, state, onAction, onOpenPage, onOpenChat)
            }
        }
    }
    if (state.isCollectionsSheetVisible) {
        DocumentCollectionsSheet(
            collections = state.collections,
            selection = state.collectionsSelection,
            isSaving = state.isSavingCollections,
            onToggle = { onAction(DetailAction.OnCollectionToggle(it)) },
            onNewCollection = { onAction(DetailAction.OnNewCollectionClick) },
            onConfirm = { onAction(DetailAction.OnCollectionsConfirm) },
            onDismiss = { onAction(DetailAction.OnCollectionsDismiss) },
        )
    }
    state.newCollectionDialog?.let { dialog ->
        CollectionNameDialog(
            isRename = false,
            name = dialog.name,
            error = dialog.error?.asString(),
            isSaving = dialog.isSaving,
            onNameChange = { onAction(DetailAction.OnNewCollectionNameChange(it)) },
            onConfirm = { onAction(DetailAction.OnNewCollectionConfirm) },
            onDismiss = { onAction(DetailAction.OnNewCollectionDismiss) },
        )
    }
    if (state.isDeleteDialogVisible) {
        DeleteDocumentDialog(
            title = state.title,
            onConfirm = { onAction(DetailAction.OnDeleteConfirm) },
            onDismiss = { onAction(DetailAction.OnDeleteDismiss) },
        )
    }
}

/** "None", the collection's name, or "3 collections". */
@Composable
private fun collectionsValue(members: List<DocumentCollectionUi>): String = when (members.size) {
    0 -> stringResource(R.string.collections_none)
    1 -> members.first().name
    else -> pluralStringResource(R.plurals.collections_count, members.size, members.size)
}

@Composable
private fun DetailTopBar(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        IconButton(onClick = onBack, modifier = Modifier.size(44.dp)) {
            Icon(RecallIcons.Back, contentDescription = stringResource(R.string.cd_back))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
        )
    }
}

@Composable
private fun LoadingBody() {
    Column(
        modifier = Modifier.padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SkeletonBlock(
            Modifier
                .fillMaxWidth()
                .height(220.dp),
            shape = MaterialTheme.shapes.large,
        )
        SummaryPlaceholder()
    }
}

/** DetailProcessing.html. */
@Composable
private fun ProcessingBody(content: DetailContent.Processing, onKeepBrowsing: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 20.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            StageCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    ProgressRing(percent = content.percent)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        DocumentStatusBadge(content.status)
                        Text(
                            text = stringResource(content.status.processingTitle()),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                        Text(
                            text = stringResource(R.string.processing_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                StageList(content.stages)
            }
            SummaryPlaceholder()
        }
        RecallButton(
            text = stringResource(R.string.keep_browsing),
            onClick = onKeepBrowsing,
            style = RecallButtonStyle.Tonal,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
        )
    }
}

/** DetailFailed.html, without "Replace file". */
@Composable
private fun FailedBody(
    content: DetailContent.Failed,
    isRetrying: Boolean,
    isDeleting: Boolean,
    onRetry: () -> Unit,
    onRemove: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 28.dp, bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .background(colors.errorContainer, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(RecallIcons.Alert, contentDescription = null, tint = colors.error, modifier = Modifier.size(32.dp))
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DocumentStatusBadge(DocumentStatus.FAILED)
                Text(
                    text = content.error.toTitleUiText().asString(),
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 6.dp),
                )
                Text(
                    text = content.error.toMessageUiText().asString(),
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = 300.dp),
                )
            }
            StageCard(padding = 18) { StageList(content.stages, spacing = 14) }
            Text(
                text = stringResource(R.string.error_code, content.error.name),
                style = MaterialTheme.typography.bodySmall,
                color = colors.outline,
            )
        }
        RecallButton(
            text = stringResource(DesignSystemR.string.action_retry),
            onClick = onRetry,
            isLoading = isRetrying,
            enabled = !isDeleting,
            leadingIcon = RecallIcons.Refresh,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
        TextButton(
            onClick = onRemove,
            enabled = !isDeleting && !isRetrying,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 20.dp),
        ) {
            Text(
                text = stringResource(R.string.action_remove_document),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

/** DetailSummary.html / DetailAsk.html / DetailInfo.html: header, then the selected tab. */
@Composable
private fun ReadyBody(
    content: DetailContent.Ready,
    state: DetailState,
    onAction: (DetailAction) -> Unit,
    onOpenPage: (page: Int) -> Unit,
    onOpenChat: (question: String?) -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        DetailTabs(selected = state.selectedTab, onSelect = { onAction(DetailAction.OnTabSelect(it)) })
        if (state.selectedTab == DetailTab.ASK) {
            AskTab(
                state = state,
                pageCount = content.info.pageCount,
                onInputChange = { onAction(DetailAction.OnAskInputChange(it)) },
                onAsk = { question ->
                    onOpenChat(question)
                    onAction(DetailAction.OnAskSent)
                },
                onContinue = { onOpenChat(null) },
                modifier = Modifier.weight(1f),
            )
            return@Column
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 18.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            DocumentHeader(info = content.info, status = content.status)
            when (state.selectedTab) {
                DetailTab.SUMMARY -> SummarySection(
                    summary = content.summary,
                    isRequesting = state.isRequestingSummary,
                    onGenerate = { onAction(DetailAction.OnGenerateSummaryClick) },
                    onPageClick = onOpenPage,
                )
                DetailTab.DETAILS -> DetailsSection(
                    info = content.info,
                    status = content.status,
                    isDeleting = state.isDeleting,
                    onDelete = { onAction(DetailAction.OnDeleteClick) },
                    collectionsValue = collectionsValue(state.memberCollections),
                    onCollectionsClick = { onAction(DetailAction.OnCollectionsClick) },
                )
                DetailTab.ASK -> Unit // drawn above, with its own scrolling and input bar
            }
        }
    }
}

/** The design's `.tabs`: left-aligned tabs with an accent underline. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DetailTabs(selected: DetailTab, onSelect: (DetailTab) -> Unit) {
    val colors = MaterialTheme.colorScheme
    PrimaryScrollableTabRow(
        selectedTabIndex = selected.ordinal,
        containerColor = colors.background,
        contentColor = colors.primary,
        edgePadding = 4.dp,
        divider = { HorizontalDivider(color = colors.outlineVariant) },
        modifier = Modifier.padding(top = 4.dp),
    ) {
        DetailTab.entries.forEach { tab ->
            Tab(
                selected = tab == selected,
                onClick = { onSelect(tab) },
                selectedContentColor = colors.primary,
                unselectedContentColor = colors.onSurfaceVariant,
                text = {
                    Text(
                        text = stringResource(tab.label()),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (tab == selected) FontWeight.SemiBold else FontWeight.Medium,
                    )
                },
            )
        }
    }
}

private fun DetailTab.label(): Int = when (this) {
    DetailTab.SUMMARY -> R.string.tab_summary
    DetailTab.ASK -> R.string.tab_ask
    DetailTab.DETAILS -> R.string.tab_details
}

@Composable
private fun StageCard(padding: Int = 20, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(padding.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) { content() }
    }
}

@Composable
private fun StageList(stages: List<StageUi>, spacing: Int = 16) {
    Column(verticalArrangement = Arrangement.spacedBy(spacing.dp)) {
        stages.forEach { stage ->
            StageRow(
                number = stage.number,
                title = stage.title.asString(),
                state = stage.state,
                detail = stage.detail?.asString(),
                trailing = stage.trailing?.asString(),
                progress = stage.progress,
            )
        }
    }
}

/** "Summary will appear here" with skeleton lines and tags, as in DetailProcessing.html. */
@Composable
private fun SummaryPlaceholder() {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = stringResource(R.string.summary_placeholder).uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.outline,
        )
        listOf(1f, 0.92f, 0.78f).forEach { fraction ->
            SkeletonBlock(
                Modifier
                    .fillMaxWidth(fraction)
                    .height(14.dp),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
            listOf(84, 64, 96).forEach { width ->
                SkeletonBlock(Modifier.size(width = width.dp, height = 28.dp), shape = PillShape)
            }
        }
    }
}

private fun DocumentStatus.processingTitle(): Int = when (this) {
    DocumentStatus.UPLOADING -> R.string.processing_uploading_title
    DocumentStatus.EMBEDDING -> R.string.processing_embedding_title
    DocumentStatus.SUMMARIZING -> R.string.processing_summarizing_title
    else -> R.string.processing_extracting_title
}

private fun previewStage(number: Int, title: String, state: StageState, detail: String? = null, trailing: String? = null, progress: Float? = null) =
    StageUi(
        number = number,
        title = UiText.DynamicString(title),
        state = state,
        detail = detail?.let(UiText::DynamicString),
        trailing = trailing?.let(UiText::DynamicString),
        progress = progress,
    )

@Composable
private fun DetailPreview(state: DetailState) {
    RecallTheme {
        DetailScreen(state = state, onAction = {}, onBack = {})
    }
}

@PreviewLightDark
@Composable
private fun DetailProcessingPreview() {
    DetailPreview(
        DetailState(
            title = "Learning Science — Ch. 3–6",
            content = DetailContent.Processing(
                status = DocumentStatus.EMBEDDING,
                percent = 62,
                stages = listOf(
                    previewStage(1, "Extracting text", StageState.Done, "48 of 48 pages", "Done"),
                    previewStage(2, "Embedding passages", StageState.Active, "30 of 48 pages indexed", "Now", 0.62f),
                    previewStage(3, "Summarizing", StageState.Waiting, trailing = "Waiting"),
                ),
            ),
        ),
    )
}

@PreviewLightDark
@Composable
private fun DetailFailedPreview() {
    DetailPreview(
        DetailState(
            title = "Annual Report 2025",
            content = DetailContent.Failed(
                error = DocumentError.PDF_LOCKED,
                stages = listOf(
                    previewStage(1, "Extracting text", StageState.Failed, "Stopped"),
                    previewStage(2, "Embedding passages", StageState.Skipped, trailing = "Skipped"),
                    previewStage(3, "Summarizing", StageState.Skipped, trailing = "Skipped"),
                ),
            ),
        ),
    )
}

@PreviewLightDark
@Composable
private fun DetailReadyPreview() {
    DetailPreview(
        DetailState(
            title = "Learning Science — Ch. 3–6",
            content = DetailContent.Ready(DocumentStatus.READY, PreviewInfo, PreviewSummary),
        ),
    )
}

@PreviewLightDark
@Composable
private fun DetailDetailsTabPreview() {
    DetailPreview(
        DetailState(
            title = "Learning Science — Ch. 3–6",
            content = DetailContent.Ready(DocumentStatus.READY, PreviewInfo, PreviewSummary),
            selectedTab = DetailTab.DETAILS,
        ),
    )
}

@PreviewLightDark
@Composable
private fun DetailWritingSummaryPreview() {
    DetailPreview(
        DetailState(
            title = "Q3 Product Strategy",
            content = DetailContent.Ready(DocumentStatus.SUMMARIZING, PreviewInfo, SummaryUi.Writing),
        ),
    )
}

@PreviewLightDark
@Composable
private fun DetailLoadingPreview() {
    DetailPreview(DetailState())
}
