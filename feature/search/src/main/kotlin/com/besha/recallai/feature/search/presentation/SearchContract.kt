package com.besha.recallai.feature.search.presentation

import androidx.compose.runtime.Immutable
import com.besha.recallai.core.designsystem.util.UiText

/**
 * The Search tab. [submittedQuery] null = the recent-searches view (design `Search`); otherwise the
 * results view (design `SearchResults`).
 */
@Immutable
internal data class SearchState(
    val query: String = "",
    val submittedQuery: String? = null,
    val recentSearches: List<String> = emptyList(),
    val results: SearchResults = SearchResults.Idle,
    /** The collection searched (M7); null = all documents. */
    val collectionId: String? = null,
    /** Name of [collectionId]; null while unknown or for all documents. */
    val collectionName: String? = null,
    /** The user's collections, for the scope sheet. The chip shows only when there is at least one. */
    val scopeOptions: List<SearchScopeOptionUi> = emptyList(),
    val isScopeSheetVisible: Boolean = false,
) {
    val isShowingResults: Boolean get() = submittedQuery != null
    val showsScopeChip: Boolean get() = scopeOptions.isNotEmpty() || collectionId != null
}

/** A collection row of the scope sheet ("All documents" is drawn separately). */
@Immutable
internal data class SearchScopeOptionUi(
    val collectionId: String,
    val name: String,
    val documentCount: Int,
) {
    /** An empty collection can't be searched (M7 decision 7). */
    val isEnabled: Boolean get() = documentCount > 0
}

internal sealed interface SearchResults {
    data object Idle : SearchResults
    data object Loading : SearchResults
    data object Empty : SearchResults
    data class Error(val message: UiText) : SearchResults

    @Immutable
    data class Content(
        val groups: List<SearchResultGroupUi>,
        val passageCount: Int,
    ) : SearchResults
}

/** The passages of one document, best first. Groups are ordered by their best passage. */
@Immutable
internal data class SearchResultGroupUi(
    val documentId: String,
    val title: String,
    val passages: List<SearchPassageUi>,
)

@Immutable
internal data class SearchPassageUi(
    val chunkId: String,
    val documentId: String,
    val page: Int,
    val snippet: String,
    /** Character ranges of [snippet] to highlight. */
    val highlights: List<IntRange>,
    /** Cosine similarity × 100, rounded. */
    val matchPercent: Int,
    /** 1..5 filled bars of the similarity meter. */
    val filledBars: Int,
)

internal sealed interface SearchAction {
    data class OnQueryChange(val query: String) : SearchAction
    data object OnSubmit : SearchAction
    data class OnRecentClick(val query: String) : SearchAction
    data class OnRemoveRecent(val query: String) : SearchAction
    data object OnClearRecents : SearchAction
    data object OnClearQuery : SearchAction
    /** Back arrow or system back in the results view: return to recent searches. */
    data object OnBackClick : SearchAction
    data object OnRetry : SearchAction
    data object OnScopeClick : SearchAction
    data object OnScopeDismiss : SearchAction

    /** [collectionId] null = all documents. */
    data class OnScopeSelect(val collectionId: String?) : SearchAction
}
