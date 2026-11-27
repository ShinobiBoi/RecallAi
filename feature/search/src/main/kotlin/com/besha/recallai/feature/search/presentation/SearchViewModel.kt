package com.besha.recallai.feature.search.presentation

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.besha.recallai.core.designsystem.util.toUiText
import com.besha.recallai.core.domain.util.onFailure
import com.besha.recallai.core.domain.util.onSuccess
import com.besha.recallai.feature.search.domain.usecase.ClearRecentSearchesUseCase
import com.besha.recallai.feature.search.domain.usecase.ObserveRecentSearchesUseCase
import com.besha.recallai.feature.search.domain.usecase.RemoveRecentSearchUseCase
import com.besha.recallai.feature.search.domain.usecase.SearchDocumentsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Search by meaning (M5). A search runs on submit only (IME search key or a recent search), never per
 * keystroke, to save embedding quota. A newer search cancels the one still running, so the last one wins.
 */
@HiltViewModel
internal class SearchViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    observeRecentSearches: ObserveRecentSearchesUseCase,
    private val searchDocuments: SearchDocumentsUseCase,
    private val removeRecentSearch: RemoveRecentSearchUseCase,
    private val clearRecentSearches: ClearRecentSearchesUseCase,
) : ViewModel() {

    private val ui = MutableStateFlow(
        SearchState(
            query = savedStateHandle.get<String>(KEY_QUERY).orEmpty(),
            submittedQuery = savedStateHandle.get<String>(KEY_SUBMITTED),
        ),
    )

    private var searchJob: Job? = null

    val state: StateFlow<SearchState> = combine(ui, observeRecentSearches()) { ui, recents ->
        ui.copy(recentSearches = recents)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ui.value)

    init {
        // After process death the results are gone; run the last search again.
        ui.value.submittedQuery?.let(::runSearch)
    }

    fun onAction(action: SearchAction) {
        when (action) {
            is SearchAction.OnQueryChange -> setQuery(action.query)
            SearchAction.OnSubmit -> submit(ui.value.query)
            is SearchAction.OnRecentClick -> submit(action.query)
            is SearchAction.OnRemoveRecent -> viewModelScope.launch { removeRecentSearch(action.query) }
            SearchAction.OnClearRecents -> viewModelScope.launch { clearRecentSearches() }
            SearchAction.OnClearQuery -> setQuery("")
            SearchAction.OnBackClick -> backToRecents()
            SearchAction.OnRetry -> ui.value.submittedQuery?.let(::runSearch)
        }
    }

    private fun setQuery(query: String) {
        savedStateHandle[KEY_QUERY] = query
        ui.update { it.copy(query = query) }
    }

    private fun submit(rawQuery: String) {
        val query = rawQuery.trim()
        if (query.isEmpty()) return
        setQuery(query)
        savedStateHandle[KEY_SUBMITTED] = query
        ui.update { it.copy(submittedQuery = query) }
        runSearch(query)
    }

    private fun runSearch(query: String) {
        searchJob?.cancel()
        ui.update { it.copy(results = SearchResults.Loading) }
        searchJob = viewModelScope.launch {
            searchDocuments(query)
                .onSuccess { hits -> ui.update { it.copy(results = hits.toSearchResults(query)) } }
                .onFailure { error -> ui.update { it.copy(results = SearchResults.Error(error.toUiText())) } }
        }
    }

    private fun backToRecents() {
        searchJob?.cancel()
        savedStateHandle[KEY_SUBMITTED] = null
        setQuery("")
        ui.update { it.copy(submittedQuery = null, results = SearchResults.Idle) }
    }

    private companion object {
        const val KEY_QUERY = "search_query"
        const val KEY_SUBMITTED = "search_submitted"
    }
}
