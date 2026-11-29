package com.besha.recallai.feature.collections.presentation.detail

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.besha.recallai.core.designsystem.components.CollectionNameDialog
import com.besha.recallai.core.designsystem.components.DocThumb
import com.besha.recallai.core.designsystem.components.DocumentStatusBadge
import com.besha.recallai.core.designsystem.components.EmptyPlaceholder
import com.besha.recallai.core.designsystem.components.RecallButton
import com.besha.recallai.core.designsystem.components.RecallButtonStyle
import com.besha.recallai.core.designsystem.components.SkeletonBlock
import com.besha.recallai.core.designsystem.theme.RecallIcons
import com.besha.recallai.core.designsystem.theme.RecallTheme
import com.besha.recallai.core.designsystem.util.ObserveAsEvents
import com.besha.recallai.core.model.DocumentStatus
import com.besha.recallai.feature.collections.R
import com.besha.recallai.feature.collections.presentation.components.CollectionsTopBar
import com.besha.recallai.feature.collections.presentation.components.PickDocumentsSheet
import com.besha.recallai.feature.collections.presentation.components.SmallTonalButton
import com.besha.recallai.feature.collections.presentation.list.CollectionMenu
import com.besha.recallai.feature.collections.presentation.list.DeleteCollectionDialog
import kotlinx.coroutines.launch
import com.besha.recallai.core.designsystem.R as DesignSystemR

@Composable
internal fun CollectionDetailRoot(
    onBack: () -> Unit,
    onOpenDocument: (documentId: String) -> Unit,
    onAsk: () -> Unit,
    onSearch: () -> Unit,
    viewModel: CollectionDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    ObserveAsEvents(viewModel.events) { event ->
        when (event) {
            is CollectionDetailEvent.ShowMessage -> scope.launch {
                snackbarHostState.showSnackbar(event.message.asString(context))
            }
            CollectionDetailEvent.Close -> onBack()
        }
    }
    CollectionDetailScreen(
        state = state,
        onAction = viewModel::onAction,
        onBack = onBack,
        onOpenDocument = onOpenDocument,
        onAsk = onAsk,
        onSearch = onSearch,
        snackbarHostState = snackbarHostState,
    )
}

/** No artboard in the design: top bar + Ask/Search buttons + the Library's document cards (M7 decision 8). */
@Composable
internal fun CollectionDetailScreen(
    state: CollectionDetailState,
    onAction: (CollectionDetailAction) -> Unit,
    onBack: () -> Unit,
    onOpenDocument: (documentId: String) -> Unit,
    onAsk: () -> Unit,
    onSearch: () -> Unit,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            CollectionsTopBar(title = state.name, onBack = onBack) {
                if (!state.isLoading) {
                    CollectionMenu(
                        name = state.name,
                        onRename = { onAction(CollectionDetailAction.OnRenameClick) },
                        onDelete = { onAction(CollectionDetailAction.OnDeleteClick) },
                    )
                }
            }
        },
    ) { innerPadding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            if (state.isLoading) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    repeat(3) {
                        SkeletonBlock(
                            Modifier
                                .fillMaxWidth()
                                .height(84.dp),
                            shape = MaterialTheme.shapes.large,
                        )
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item(key = "actions") {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            RecallButton(
                                text = stringResource(R.string.collection_ask),
                                onClick = onAsk,
                                enabled = state.canAsk,
                                leadingIcon = RecallIcons.Chat,
                                height = 48.dp,
                                modifier = Modifier.weight(1f),
                            )
                            RecallButton(
                                text = stringResource(R.string.collection_search),
                                onClick = onSearch,
                                enabled = state.canSearch,
                                style = RecallButtonStyle.Tonal,
                                leadingIcon = RecallIcons.Search,
                                height = 48.dp,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    item(key = "header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = pluralStringResource(R.plurals.documents_count, state.documents.size, state.documents.size),
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier
                                    .weight(1f)
                                    .semantics { heading() },
                            )
                            SmallTonalButton(
                                text = stringResource(R.string.collection_add_documents),
                                icon = RecallIcons.Plus,
                                onClick = { onAction(CollectionDetailAction.OnAddDocumentsClick) },
                            )
                        }
                    }
                    if (state.documents.isEmpty()) {
                        item(key = "empty") {
                            EmptyPlaceholder(
                                icon = RecallIcons.File,
                                title = stringResource(R.string.collection_empty_title),
                                body = stringResource(R.string.collection_empty_body),
                                modifier = Modifier.fillParentMaxHeight(0.6f),
                            )
                        }
                    } else if (!state.canAsk) {
                        item(key = "not-ready") {
                            Text(
                                text = stringResource(R.string.collection_none_ready),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    items(state.documents, key = { it.id }) { document ->
                        CollectionDocumentRow(
                            document = document,
                            isRemoving = document.id in state.removingIds,
                            onClick = { onOpenDocument(document.id) },
                            onRemove = { onAction(CollectionDetailAction.OnRemoveDocument(document.id)) },
                            modifier = Modifier.animateItem(),
                        )
                    }
                }
            }
        }
    }

    if (state.isPickerVisible) {
        PickDocumentsSheet(
            documents = state.pickable,
            selection = state.pickerSelection,
            isAdding = state.isAdding,
            onToggle = { onAction(CollectionDetailAction.OnPickerToggle(it)) },
            onConfirm = { onAction(CollectionDetailAction.OnPickerConfirm) },
            onDismiss = { onAction(CollectionDetailAction.OnPickerDismiss) },
        )
    }
    state.nameDialog?.let { dialog ->
        CollectionNameDialog(
            isRename = true,
            name = dialog.name,
            error = dialog.error?.asString(),
            isSaving = dialog.isSaving,
            onNameChange = { onAction(CollectionDetailAction.OnNameChange(it)) },
            onConfirm = { onAction(CollectionDetailAction.OnNameConfirm) },
            onDismiss = { onAction(CollectionDetailAction.OnNameDismiss) },
        )
    }
    if (state.isDeleteDialogVisible) {
        DeleteCollectionDialog(
            name = state.name,
            onConfirm = { onAction(CollectionDetailAction.OnDeleteConfirm) },
            onDismiss = { onAction(CollectionDetailAction.OnDeleteDismiss) },
        )
    }
}

/** A Library-style card (`.card.row`) with a remove button: removing never deletes the document. */
@Composable
private fun CollectionDocumentRow(
    document: CollectionDocumentUi,
    isRemoving: Boolean,
    onClick: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, top = 14.dp, bottom = 14.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            DocThumb(label = stringResource(DesignSystemR.string.doc_type_pdf), isError = document.status == DocumentStatus.FAILED)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = document.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                document.pageCount?.let { pages ->
                    Text(
                        text = pluralStringResource(R.plurals.pages_count, pages, pages),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outline,
                    )
                }
                DocumentStatusBadge(document.status)
            }
            IconButton(onClick = onRemove, enabled = !isRemoving, modifier = Modifier.size(44.dp)) {
                if (isRemoving) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Icon(
                        RecallIcons.Close,
                        contentDescription = stringResource(R.string.cd_remove_document, document.title),
                        tint = MaterialTheme.colorScheme.outline,
                    )
                }
            }
        }
    }
}

private val previewDocuments = listOf(
    CollectionDocumentUi("1", "Lecture 1 — Cells", 21, DocumentStatus.READY),
    CollectionDocumentUi("2", "Lecture 2 — Genetics", 18, DocumentStatus.EMBEDDING),
)

@PreviewLightDark
@Composable
private fun CollectionDetailPreview() {
    RecallTheme {
        Box(Modifier.background(MaterialTheme.colorScheme.background)) {
            CollectionDetailScreen(
                state = CollectionDetailState(name = "Subject A", documents = previewDocuments, readyCount = 1, isLoading = false),
                onAction = {},
                onBack = {},
                onOpenDocument = {},
                onAsk = {},
                onSearch = {},
            )
        }
    }
}

@PreviewLightDark
@Composable
private fun CollectionDetailEmptyPreview() {
    RecallTheme {
        CollectionDetailScreen(
            state = CollectionDetailState(name = "Subject A", isLoading = false),
            onAction = {},
            onBack = {},
            onOpenDocument = {},
            onAsk = {},
            onSearch = {},
        )
    }
}
