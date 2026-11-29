package com.besha.recallai.feature.search.presentation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.besha.recallai.core.designsystem.components.EmptyPlaceholder
import com.besha.recallai.core.designsystem.components.RecallButton
import com.besha.recallai.core.designsystem.components.RecallButtonStyle
import com.besha.recallai.core.designsystem.components.SkeletonBlock
import com.besha.recallai.core.designsystem.theme.RecallIcons
import com.besha.recallai.core.designsystem.theme.RecallTheme
import com.besha.recallai.core.designsystem.util.UiText
import com.besha.recallai.feature.search.R
import com.besha.recallai.feature.search.presentation.components.PassageCard
import com.besha.recallai.feature.search.presentation.components.PreviewPassage
import com.besha.recallai.feature.search.presentation.components.RecentSearchRow
import com.besha.recallai.feature.search.presentation.components.ResultGroupHeader
import com.besha.recallai.feature.search.presentation.components.SearchField
import com.besha.recallai.feature.search.presentation.components.SearchScopeChip
import com.besha.recallai.feature.search.presentation.components.SearchScopeSheet
import java.util.Locale

@Composable
internal fun SearchRoot(
    onResultClick: (SearchResultTarget) -> Unit,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // In the results view, system back returns to recent searches before leaving the tab.
    BackHandler(enabled = state.isShowingResults) { viewModel.onAction(SearchAction.OnBackClick) }
    SearchScreen(
        state = state,
        onAction = viewModel::onAction,
        onResultClick = onResultClick,
    )
}

/** Recent searches (design `Search`) or results grouped by document (design `SearchResults`). */
@Composable
internal fun SearchScreen(
    state: SearchState,
    onAction: (SearchAction) -> Unit,
    onResultClick: (SearchResultTarget) -> Unit,
) {
    val keyboard = LocalSoftwareKeyboardController.current
    val submit = {
        keyboard?.hide()
        onAction(SearchAction.OnSubmit)
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 8.dp),
    ) {
        if (state.isShowingResults) {
            Row(
                modifier = Modifier.padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledTonalIconButton(
                    onClick = { onAction(SearchAction.OnBackClick) },
                    modifier = Modifier.size(44.dp),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                ) {
                    Icon(imageVector = RecallIcons.Back, contentDescription = stringResource(R.string.cd_back))
                }
                SearchField(
                    query = state.query,
                    onQueryChange = { onAction(SearchAction.OnQueryChange(it)) },
                    onSearch = submit,
                    onClear = { onAction(SearchAction.OnClearQuery) },
                    showLeadingIcon = false,
                    height = 48.dp,
                    modifier = Modifier.weight(1f),
                )
            }
            ScopeChipRow(state, onAction)
        } else {
            Text(
                text = stringResource(R.string.search_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .padding(horizontal = 20.dp)
                    .semantics { heading() },
            )
            SearchField(
                query = state.query,
                onQueryChange = { onAction(SearchAction.OnQueryChange(it)) },
                onSearch = submit,
                onClear = { onAction(SearchAction.OnClearQuery) },
                modifier = Modifier
                    .padding(horizontal = 20.dp)
                    .padding(top = 16.dp),
            )
            ScopeChipRow(state, onAction)
        }

        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            if (state.isShowingResults) {
                ResultsBody(state.results, isCollection = state.collectionId != null, onAction, onResultClick)
            } else {
                RecentsBody(
                    recents = state.recentSearches,
                    onRecentClick = { query ->
                        keyboard?.hide()
                        onAction(SearchAction.OnRecentClick(query))
                    },
                    onAction = onAction,
                )
            }
        }
    }
}

@Composable
private fun ScopeChipRow(state: SearchState, onAction: (SearchAction) -> Unit) {
    if (state.showsScopeChip) {
        SearchScopeChip(
            collectionName = state.collectionName,
            isCollection = state.collectionId != null,
            onClick = { onAction(SearchAction.OnScopeClick) },
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 10.dp),
        )
    }
    if (state.isScopeSheetVisible) {
        SearchScopeSheet(
            selectedCollectionId = state.collectionId,
            options = state.scopeOptions,
            onSelect = { onAction(SearchAction.OnScopeSelect(it)) },
            onDismiss = { onAction(SearchAction.OnScopeDismiss) },
        )
    }
}

@Composable
private fun RecentsBody(
    recents: List<String>,
    onRecentClick: (String) -> Unit,
    onAction: (SearchAction) -> Unit,
) {
    LazyColumn(contentPadding = PaddingValues(top = 16.dp, bottom = 24.dp)) {
        if (recents.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.recent_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }
            return@LazyColumn
        }
        item {
            Row(
                modifier = Modifier
                    .padding(start = 20.dp, end = 8.dp)
                    .heightIn(min = 36.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.recent_searches).uppercase(Locale.getDefault()),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .weight(1f)
                        .semantics { heading() },
                )
                TextButton(onClick = { onAction(SearchAction.OnClearRecents) }) {
                    Text(
                        text = stringResource(R.string.recent_clear),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
        items(recents, key = { it }) { query ->
            RecentSearchRow(
                query = query,
                onClick = { onRecentClick(query) },
                onRemove = { onAction(SearchAction.OnRemoveRecent(query)) },
            )
        }
    }
}

@Composable
private fun ResultsBody(
    results: SearchResults,
    isCollection: Boolean,
    onAction: (SearchAction) -> Unit,
    onResultClick: (SearchResultTarget) -> Unit,
) {
    when (results) {
        SearchResults.Idle -> Unit
        SearchResults.Loading -> LoadingResults()
        SearchResults.Empty -> EmptyPlaceholder(
            icon = RecallIcons.Search,
            title = stringResource(R.string.results_empty_title),
            body = stringResource(if (isCollection) R.string.results_empty_body_collection else R.string.results_empty_body),
            action = if (isCollection) {
                {
                    RecallButton(
                        text = stringResource(R.string.search_all_instead),
                        onClick = { onAction(SearchAction.OnScopeSelect(null)) },
                        style = RecallButtonStyle.Tonal,
                        leadingIcon = RecallIcons.Library,
                        height = 44.dp,
                    )
                }
            } else {
                null
            },
        )
        is SearchResults.Error -> ErrorResults(results.message, onRetry = { onAction(SearchAction.OnRetry) })
        is SearchResults.Content -> LazyColumn(
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                val documents = pluralStringResource(R.plurals.results_documents, results.groups.size, results.groups.size)
                Text(
                    text = pluralStringResource(
                        R.plurals.results_caption,
                        results.passageCount,
                        results.passageCount,
                        documents,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            results.groups.forEachIndexed { index, group ->
                resultGroup(group, isFirst = index == 0, onResultClick = onResultClick)
            }
        }
    }
}

private fun LazyListScope.resultGroup(
    group: SearchResultGroupUi,
    isFirst: Boolean,
    onResultClick: (SearchResultTarget) -> Unit,
) {
    item(key = "header-${group.documentId}") {
        ResultGroupHeader(
            title = group.title,
            matchCount = group.passages.size,
            modifier = Modifier.padding(top = if (isFirst) 0.dp else 6.dp),
        )
    }
    items(group.passages, key = { it.chunkId }) { passage ->
        PassageCard(
            passage = passage,
            documentTitle = group.title,
            onClick = { onResultClick(SearchResultTarget(passage.documentId, passage.page, passage.snippet)) },
        )
    }
}

@Composable
private fun LoadingResults() {
    Column(
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SkeletonBlock(Modifier.size(width = 200.dp, height = 14.dp))
        repeat(3) {
            SkeletonBlock(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp),
                shape = MaterialTheme.shapes.large,
            )
        }
    }
}

@Composable
private fun ErrorResults(message: UiText, onRetry: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
    ) {
        Text(
            text = stringResource(R.string.results_error_title),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Text(
            text = message.asString(),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 280.dp),
        )
        RecallButton(
            text = stringResource(R.string.results_retry),
            onClick = onRetry,
            style = RecallButtonStyle.Tonal,
            leadingIcon = RecallIcons.Refresh,
            height = 44.dp,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

@PreviewLightDark
@Composable
private fun SearchRecentsPreview() {
    RecallTheme {
        SearchScreen(
            state = SearchState(recentSearches = listOf("how to remember things longer", "deadlines in the strategy doc")),
            onAction = {},
            onResultClick = {},
        )
    }
}

@PreviewLightDark
@Composable
private fun SearchResultsPreview() {
    RecallTheme {
        SearchScreen(
            state = SearchState(
                query = "how to remember things longer",
                submittedQuery = "how to remember things longer",
                results = SearchResults.Content(
                    groups = listOf(
                        SearchResultGroupUi(
                            documentId = "d1",
                            title = "Learning_Science.pdf",
                            passages = listOf(PreviewPassage, PreviewPassage.copy(chunkId = "c2", page = 14, matchPercent = 71, filledBars = 3)),
                        ),
                    ),
                    passageCount = 2,
                ),
            ),
            onAction = {},
            onResultClick = {},
        )
    }
}
