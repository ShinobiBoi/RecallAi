package com.besha.recallai.feature.library.presentation

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.besha.recallai.core.designsystem.components.RecallButton
import com.besha.recallai.core.designsystem.components.SkeletonBlock
import com.besha.recallai.core.designsystem.theme.PillShape
import com.besha.recallai.core.designsystem.theme.RecallIcons
import com.besha.recallai.core.designsystem.theme.RecallTheme
import com.besha.recallai.core.designsystem.util.ObserveAsEvents
import com.besha.recallai.core.designsystem.util.UiText
import com.besha.recallai.core.model.DocumentStatus
import com.besha.recallai.core.model.RelativeTime
import com.besha.recallai.feature.library.R
import com.besha.recallai.feature.library.domain.TimeOfDay
import com.besha.recallai.feature.library.presentation.components.AddPdfSheet
import com.besha.recallai.feature.library.presentation.components.CollectionsRow
import com.besha.recallai.feature.library.presentation.components.DocumentRow
import com.besha.recallai.feature.library.presentation.components.DocumentRowSkeleton
import kotlinx.coroutines.launch

private const val PDF_MIME_TYPE = "application/pdf"

@Composable
internal fun LibraryRoot(
    onSearchClick: () -> Unit,
    onProfileClick: () -> Unit,
    onDocumentClick: (documentId: String) -> Unit,
    onCollectionsClick: () -> Unit,
    onCollectionClick: (collectionId: String) -> Unit,
    onNewCollectionClick: () -> Unit,
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    // The system picker; a null result means the user backed out.
    val pdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.onAction(LibraryAction.OnPdfPicked(uri.toString()))
    }

    ObserveAsEvents(viewModel.events) { event ->
        when (event) {
            is LibraryEvent.ShowMessage -> scope.launch {
                snackbarHostState.showSnackbar(event.message.asString(context))
            }
        }
    }

    LibraryScreen(
        state = state,
        onAction = viewModel::onAction,
        onSearchClick = onSearchClick,
        onProfileClick = onProfileClick,
        onDocumentClick = onDocumentClick,
        onCollectionsClick = onCollectionsClick,
        onCollectionClick = onCollectionClick,
        onNewCollectionClick = onNewCollectionClick,
        onUploadPdfClick = {
            viewModel.onAction(LibraryAction.OnAddSheetDismiss)
            pdfPicker.launch(arrayOf(PDF_MIME_TYPE))
        },
        snackbarHostState = snackbarHostState,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LibraryScreen(
    state: LibraryState,
    onAction: (LibraryAction) -> Unit,
    onSearchClick: () -> Unit,
    onProfileClick: () -> Unit,
    onDocumentClick: (documentId: String) -> Unit,
    onUploadPdfClick: () -> Unit,
    onCollectionsClick: () -> Unit = {},
    onCollectionClick: (collectionId: String) -> Unit = {},
    onNewCollectionClick: () -> Unit = {},
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        // The bottom-bar scaffold in :app already handles system insets.
        contentWindowInsets = WindowInsets(0),
        floatingActionButton = {
            // The empty and loading designs have no FAB: the empty state has its own button.
            if (!state.isLoading && !state.isEmpty) {
                AddFab(isImporting = state.isImporting, onClick = { onAction(LibraryAction.OnAddClick) })
            }
        },
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = { onAction(LibraryAction.OnRefresh) },
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                // Bottom space keeps the last card clear of the FAB.
                contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item(key = "header") {
                    LibraryHeader(state = state, onProfileClick = onProfileClick)
                }
                item(key = "search") {
                    if (state.isLoading) {
                        SkeletonBlock(
                            modifier = Modifier
                                .padding(horizontal = 20.dp)
                                .fillMaxWidth()
                                .height(52.dp),
                            shape = PillShape,
                        )
                    } else {
                        SearchBarButton(onClick = onSearchClick)
                    }
                }
                when {
                    state.isLoading -> items(SKELETON_ROWS) { (title, meta) ->
                        DocumentRowSkeleton(title, meta, Modifier.padding(horizontal = 20.dp))
                    }
                    state.isEmpty -> item(key = "empty") {
                        EmptyLibrary(
                            onAddClick = { onAction(LibraryAction.OnAddClick) },
                            modifier = Modifier.fillParentMaxHeight(0.75f),
                        )
                    }
                    else -> {
                        item(key = "collections") {
                            CollectionsRow(
                                collections = state.collections,
                                onSeeAllClick = onCollectionsClick,
                                onCollectionClick = onCollectionClick,
                                onNewCollectionClick = onNewCollectionClick,
                            )
                        }
                        val row: @Composable LazyItemScope.(DocumentUi) -> Unit = { document ->
                            DocumentRow(
                                document = document,
                                onClick = { onDocumentClick(document.id) },
                                onRetryClick = { onAction(LibraryAction.OnRetryClick(document.id)) },
                                modifier = Modifier
                                    .padding(horizontal = 20.dp)
                                    .animateItem(),
                            )
                        }
                        if (state.processing.isNotEmpty()) {
                            item(key = "processing") { SectionLabel(stringResource(R.string.section_processing)) }
                            items(state.processing, key = { it.id }) { row(it) }
                        }
                        if (state.needsAttention.isNotEmpty()) {
                            item(key = "attention") { SectionLabel(stringResource(R.string.section_needs_attention)) }
                            items(state.needsAttention, key = { it.id }) { row(it) }
                        }
                        if (state.recent.isNotEmpty()) {
                            item(key = "recent") { RecentHeader() }
                            items(state.recent, key = { it.id }) { row(it) }
                        }
                    }
                }
            }
        }
    }

    if (state.isAddSheetOpen) {
        AddPdfSheet(
            onUploadPdfClick = onUploadPdfClick,
            onDismiss = { onAction(LibraryAction.OnAddSheetDismiss) },
        )
    }
}

/** Title widths of the three loading cards in LibraryLoading.html. */
private val SKELETON_ROWS = listOf(0.8f to 0.4f, 0.65f to 0.45f, 0.72f to 0.35f)

@Composable
private fun LibraryHeader(state: LibraryState, onProfileClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(if (state.isLoading) 8.dp else 0.dp)) {
            if (state.isLoading) {
                SkeletonBlock(Modifier.size(width = 110.dp, height = 12.dp))
            } else {
                Text(
                    text = greeting(state),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline,
                )
            }
            Text(
                text = stringResource(R.string.library_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
        if (state.isLoading) {
            SkeletonBlock(Modifier.size(44.dp), shape = CircleShape)
        } else {
            val profileLabel = stringResource(R.string.cd_open_profile)
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
                    .clickable(onClickLabel = profileLabel, role = Role.Button, onClick = onProfileClick),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = state.avatarInitial,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
    }
}

@Composable
private fun greeting(state: LibraryState): String {
    // While anything is processing, the caption counts it (LibraryProcessing.html).
    val inProgress = state.processing.size
    if (inProgress > 0) return pluralStringResource(R.plurals.documents_in_progress, inProgress, inProgress)
    val name = state.firstName
    // The empty-library design says "Welcome" instead of the time-of-day greeting.
    if (state.isEmpty) {
        return if (name == null) stringResource(R.string.welcome) else stringResource(R.string.welcome_name, name)
    }
    return when (state.timeOfDay) {
        TimeOfDay.MORNING ->
            if (name == null) stringResource(R.string.greeting_morning) else stringResource(R.string.greeting_morning_name, name)
        TimeOfDay.AFTERNOON ->
            if (name == null) stringResource(R.string.greeting_afternoon) else stringResource(R.string.greeting_afternoon_name, name)
        TimeOfDay.EVENING ->
            if (name == null) stringResource(R.string.greeting_evening) else stringResource(R.string.greeting_evening_name, name)
    }
}

/** The `.search` pill. It opens the Search tab; the filter icon is hidden (PDF only). */
@Composable
private fun SearchBarButton(onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = PillShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .padding(horizontal = 20.dp)
            .fillMaxWidth()
            .height(52.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(RecallIcons.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = stringResource(R.string.search_hint),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

/** Section label (`.lbl`): "Processing", "Needs attention". */
@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.outline,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .semantics { heading() },
    )
}

@Composable
private fun RecentHeader() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.recent),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = stringResource(R.string.newest_first),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.outline,
        )
    }
}

@Composable
private fun AddFab(isImporting: Boolean, onClick: () -> Unit) {
    ExtendedFloatingActionButton(
        onClick = { if (!isImporting) onClick() },
        shape = MaterialTheme.shapes.large,
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 6.dp),
        icon = {
            if (isImporting) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp,
                )
            } else {
                Icon(RecallIcons.Plus, contentDescription = null)
            }
        },
        text = {
            Text(
                text = stringResource(if (isImporting) R.string.adding_pdf else R.string.add),
                style = MaterialTheme.typography.labelLarge,
            )
        },
    )
}

/** LibraryEmpty.html: two tilted cards behind a spark badge, copy and one button ("Explore with a sample" hidden). */
@Composable
private fun EmptyLibrary(onAddClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
    ) {
        EmptyIllustration()
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.empty_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(R.string.empty_body),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 280.dp),
            )
        }
        RecallButton(
            text = stringResource(R.string.empty_action),
            onClick = onAddClick,
            leadingIcon = RecallIcons.Plus,
        )
    }
}

@Composable
private fun EmptyIllustration() {
    val colors = MaterialTheme.colorScheme
    Box(Modifier.size(width = 160.dp, height = 140.dp)) {
        IllustrationCard(Modifier.offset(x = 14.dp, y = 18.dp).rotate(-8f))
        IllustrationCard(Modifier.offset(x = 52.dp, y = 8.dp).rotate(7f))
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(56.dp)
                .background(colors.primary, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(RecallIcons.Spark, contentDescription = null, tint = colors.onPrimary, modifier = Modifier.size(28.dp))
        }
    }
}

@Composable
private fun IllustrationCard(modifier: Modifier) {
    Surface(
        modifier = modifier.size(width = 96.dp, height = 120.dp),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 2.dp,
    ) {}
}

private val previewProcessing = listOf(
    DocumentUi(
        id = "1",
        title = "Biochemistry Ch. 4 — Enzymes",
        pageCount = 41,
        addedAt = RelativeTime.MinutesAgo(12),
        status = DocumentStatus.EXTRACTING,
        progress = 0.22f,
        statusLine = UiText.DynamicString("Extracting text · page 9 of 41"),
    ),
    DocumentUi(
        id = "2",
        title = "Learning Science — Ch. 3–6",
        pageCount = 48,
        addedAt = RelativeTime.JustNow,
        status = DocumentStatus.EMBEDDING,
        progress = 0.62f,
        statusLine = UiText.DynamicString("Embedding passages · 62%"),
    ),
)
private val previewFailed = listOf(
    DocumentUi(
        id = "3",
        title = "Annual Report 2025",
        pageCount = 30,
        addedAt = RelativeTime.HoursAgo(3),
        status = DocumentStatus.FAILED,
        progress = null,
        statusLine = UiText.DynamicString("Password-protected"),
    ),
)
private val previewReady = listOf(
    DocumentUi("4", "Q3 Product Strategy", 22, RelativeTime.Yesterday, DocumentStatus.READY, null),
)

@Composable
private fun LibraryScreenPreview(state: LibraryState) {
    RecallTheme {
        LibraryScreen(
            state = state,
            onAction = {},
            onSearchClick = {},
            onProfileClick = {},
            onDocumentClick = {},
            onUploadPdfClick = {},
        )
    }
}

@PreviewLightDark
@Composable
private fun LibraryListPreview() {
    LibraryScreenPreview(
        LibraryState(firstName = "Amira", avatarInitial = "A", recent = previewReady, isLoading = false),
    )
}

@PreviewLightDark
@Composable
private fun LibraryProcessingPreview() {
    LibraryScreenPreview(
        LibraryState(
            firstName = "Amira",
            avatarInitial = "A",
            processing = previewProcessing,
            needsAttention = previewFailed,
            recent = previewReady,
            isLoading = false,
        ),
    )
}

@PreviewLightDark
@Composable
private fun LibraryEmptyPreview() {
    LibraryScreenPreview(LibraryState(firstName = "Amira", avatarInitial = "A", isLoading = false))
}

@PreviewLightDark
@Composable
private fun LibraryLoadingPreview() {
    LibraryScreenPreview(LibraryState(isLoading = true))
}

@PreviewLightDark
@Composable
private fun LibraryImportingPreview() {
    LibraryScreenPreview(
        LibraryState(
            firstName = null,
            avatarInitial = "Z",
            recent = previewReady,
            isLoading = false,
            isImporting = true,
            timeOfDay = TimeOfDay.EVENING,
        ),
    )
}
