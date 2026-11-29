package com.besha.recallai.feature.collections.presentation.list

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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.besha.recallai.core.designsystem.components.CollectionNameDialog
import com.besha.recallai.core.designsystem.components.EmptyPlaceholder
import com.besha.recallai.core.designsystem.components.RecallButton
import com.besha.recallai.core.designsystem.components.SkeletonBlock
import com.besha.recallai.core.designsystem.theme.RecallIcons
import com.besha.recallai.core.designsystem.theme.RecallTheme
import com.besha.recallai.core.designsystem.util.ObserveAsEvents
import com.besha.recallai.core.designsystem.util.relativeTimeText
import com.besha.recallai.core.model.RelativeTime
import com.besha.recallai.feature.collections.R
import com.besha.recallai.feature.collections.presentation.components.CollectionsTopBar
import com.besha.recallai.feature.collections.presentation.components.FolderTile
import com.besha.recallai.feature.collections.presentation.components.SmallTonalButton
import kotlinx.coroutines.launch
import com.besha.recallai.core.designsystem.R as DesignSystemR

@Composable
internal fun CollectionsRoot(
    onBack: () -> Unit,
    onOpenCollection: (collectionId: String) -> Unit,
    viewModel: CollectionsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    ObserveAsEvents(viewModel.events) { event ->
        when (event) {
            is CollectionsEvent.ShowMessage -> scope.launch {
                snackbarHostState.showSnackbar(event.message.asString(context))
            }
            is CollectionsEvent.OpenCollection -> onOpenCollection(event.collectionId)
        }
    }
    CollectionsScreen(
        state = state,
        onAction = viewModel::onAction,
        onBack = onBack,
        onCollectionClick = onOpenCollection,
        snackbarHostState = snackbarHostState,
    )
}

/** List of collection cards, "New" in the top bar and a dashed "New collection" row (design `Collections`). */
@Composable
internal fun CollectionsScreen(
    state: CollectionsState,
    onAction: (CollectionsAction) -> Unit,
    onBack: () -> Unit,
    onCollectionClick: (collectionId: String) -> Unit,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            CollectionsTopBar(
                title = stringResource(R.string.collections_title),
                onBack = onBack,
            ) {
                SmallTonalButton(
                    text = stringResource(R.string.collections_new_short),
                    icon = RecallIcons.Plus,
                    onClick = { onAction(CollectionsAction.OnNewClick) },
                    modifier = Modifier.padding(end = 8.dp),
                )
            }
        },
    ) { innerPadding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when {
                state.isLoading -> LazyColumn(
                    contentPadding = PaddingValues(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(3) {
                        SkeletonBlock(
                            Modifier
                                .fillMaxWidth()
                                .height(72.dp),
                            shape = MaterialTheme.shapes.large,
                        )
                    }
                }
                state.isEmpty -> EmptyPlaceholder(
                    icon = RecallIcons.Folder,
                    title = stringResource(R.string.collections_empty_title),
                    body = stringResource(R.string.collections_empty_body),
                    action = {
                        RecallButton(
                            text = stringResource(R.string.collections_new),
                            onClick = { onAction(CollectionsAction.OnNewClick) },
                            leadingIcon = RecallIcons.Plus,
                            height = 48.dp,
                        )
                    },
                )
                else -> LazyColumn(
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(state.collections, key = { it.id }) { collection ->
                        CollectionCard(
                            collection = collection,
                            onClick = { onCollectionClick(collection.id) },
                            onRename = { onAction(CollectionsAction.OnRenameClick(collection.id)) },
                            onDelete = { onAction(CollectionsAction.OnDeleteClick(collection.id)) },
                            modifier = Modifier.animateItem(),
                        )
                    }
                    item(key = "new") {
                        NewCollectionRow(onClick = { onAction(CollectionsAction.OnNewClick) })
                    }
                }
            }
        }
    }

    state.nameDialog?.let { dialog ->
        CollectionNameDialog(
            isRename = dialog.renamingId != null,
            name = dialog.name,
            error = dialog.error?.asString(),
            isSaving = dialog.isSaving,
            onNameChange = { onAction(CollectionsAction.OnNameChange(it)) },
            onConfirm = { onAction(CollectionsAction.OnNameConfirm) },
            onDismiss = { onAction(CollectionsAction.OnNameDismiss) },
        )
    }
    state.deleteTarget?.let { target ->
        DeleteCollectionDialog(
            name = target.name,
            onConfirm = { onAction(CollectionsAction.OnDeleteConfirm) },
            onDismiss = { onAction(CollectionsAction.OnDeleteDismiss) },
        )
    }
}

/** `.card.row`: folder tile, name, "N documents · updated today", More menu (Rename, Delete). */
@Composable
private fun CollectionCard(
    collection: CollectionRowUi,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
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
            modifier = Modifier.padding(start = 16.dp, top = 14.dp, bottom = 14.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            FolderTile()
            Column(Modifier.weight(1f)) {
                Text(
                    text = collection.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(
                        R.string.collection_meta,
                        pluralStringResource(R.plurals.documents_count, collection.documentCount, collection.documentCount),
                        relativeTimeText(collection.updatedAt),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline,
                    maxLines = 1,
                )
            }
            CollectionMenu(name = collection.name, onRename = onRename, onDelete = onDelete)
        }
    }
}

@Composable
internal fun CollectionMenu(name: String, onRename: () -> Unit, onDelete: () -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }, modifier = Modifier.size(44.dp)) {
            Icon(
                RecallIcons.More,
                contentDescription = stringResource(R.string.cd_collection_menu, name),
                tint = MaterialTheme.colorScheme.outline,
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.collection_rename)) },
                leadingIcon = { Icon(RecallIcons.Edit, contentDescription = null) },
                onClick = {
                    expanded = false
                    onRename()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.collection_delete), color = MaterialTheme.colorScheme.error) },
                leadingIcon = { Icon(RecallIcons.Trash, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                onClick = {
                    expanded = false
                    onDelete()
                },
            )
        }
    }
}

/** The design's dashed "New collection" row. */
@Composable
private fun NewCollectionRow(onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.background,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(RecallIcons.Plus, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Text(
                text = stringResource(R.string.collections_new),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
internal fun DeleteCollectionDialog(name: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.delete_collection_title, name)) },
        text = { Text(stringResource(R.string.delete_collection_body)) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.collection_delete), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(DesignSystemR.string.action_cancel)) }
        },
        containerColor = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.extraLarge,
    )
}

private val previewRows = listOf(
    CollectionRowUi("1", "Subject A", 2, RelativeTime.JustNow),
    CollectionRowUi("2", "Exam prep", 5, RelativeTime.Yesterday),
)

@PreviewLightDark
@Composable
private fun CollectionsScreenPreview() {
    RecallTheme {
        Box(Modifier.background(MaterialTheme.colorScheme.background)) {
            CollectionsScreen(
                state = CollectionsState(collections = previewRows, isLoading = false),
                onAction = {},
                onBack = {},
                onCollectionClick = {},
            )
        }
    }
}

@PreviewLightDark
@Composable
private fun CollectionsEmptyPreview() {
    RecallTheme {
        CollectionsScreen(state = CollectionsState(isLoading = false), onAction = {}, onBack = {}, onCollectionClick = {})
    }
}
