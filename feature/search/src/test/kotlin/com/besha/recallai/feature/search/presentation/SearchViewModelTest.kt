package com.besha.recallai.feature.search.presentation

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isInstanceOf
import assertk.assertions.isNull
import assertk.assertions.isTrue
import assertk.assertions.prop
import com.besha.recallai.core.designsystem.util.UiText
import com.besha.recallai.core.domain.util.DataError
import com.besha.recallai.core.domain.util.Result
import com.besha.recallai.core.model.SearchHit
import com.besha.recallai.core.testing.FakeSearchRepository
import com.besha.recallai.core.testing.MainDispatcherExtension
import com.besha.recallai.feature.search.domain.usecase.ClearRecentSearchesUseCase
import com.besha.recallai.feature.search.domain.usecase.ObserveRecentSearchesUseCase
import com.besha.recallai.feature.search.domain.usecase.RemoveRecentSearchUseCase
import com.besha.recallai.feature.search.domain.usecase.SearchDocumentsUseCase
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension
import com.besha.recallai.core.designsystem.R as DesignSystemR

/*
 * Break vectors: blank or space-only submits, a second search while the first is still loading (last one
 * wins), a failed search and its retry, a recent search tapped, recents with different case, process
 * death mid-results, going back while loading.
 */
class SearchViewModelTest {

    @JvmField
    @RegisterExtension
    val mainDispatcher = MainDispatcherExtension()

    private val repository = FakeSearchRepository()
    private val hit = SearchHit(
        chunkId = "c1",
        documentId = "d1",
        documentTitle = "Learning.pdf",
        page = 3,
        content = "Spaced repetition helps memory.",
        similarity = 0.8f,
    )

    private fun createViewModel(savedState: SavedStateHandle = SavedStateHandle()) = SearchViewModel(
        savedStateHandle = savedState,
        observeRecentSearches = ObserveRecentSearchesUseCase(repository),
        searchDocuments = SearchDocumentsUseCase(repository),
        removeRecentSearch = RemoveRecentSearchUseCase(repository),
        clearRecentSearches = ClearRecentSearchesUseCase(repository),
    )

    @Test
    fun `blank submit does nothing`() = runTest {
        val viewModel = createViewModel()
        viewModel.state.test {
            viewModel.onAction(SearchAction.OnQueryChange("   "))
            viewModel.onAction(SearchAction.OnSubmit)

            val state = expectMostRecentItem()
            assertThat(state.isShowingResults).isFalse()
            assertThat(state.results).isEqualTo(SearchResults.Idle)
        }
        assertThat(repository.searches).isEmpty()
    }

    @Test
    fun `submit trims the query, shows loading, then results, and saves the recent search`() = runTest {
        val gate = CompletableDeferred<Unit>()
        repository.gates["spaced repetition"] = gate
        repository.searchResult = Result.Success(listOf(hit))
        val viewModel = createViewModel()

        viewModel.state.test {
            viewModel.onAction(SearchAction.OnQueryChange("  spaced repetition "))
            viewModel.onAction(SearchAction.OnSubmit)
            val loading = expectMostRecentItem()
            assertThat(loading.submittedQuery).isEqualTo("spaced repetition")
            assertThat(loading.query).isEqualTo("spaced repetition")
            assertThat(loading.results).isEqualTo(SearchResults.Loading)

            gate.complete(Unit)
            val done = expectMostRecentItem()
            assertThat(done.results).isInstanceOf<SearchResults.Content>()
                .prop(SearchResults.Content::passageCount).isEqualTo(1)
            assertThat(done.recentSearches).containsExactly("spaced repetition")
        }
        assertThat(repository.searches).containsExactly("spaced repetition")
    }

    @Test
    fun `no matches shows the empty state`() = runTest {
        val viewModel = createViewModel()
        viewModel.state.test {
            viewModel.onAction(SearchAction.OnQueryChange("zebra carburetor"))
            viewModel.onAction(SearchAction.OnSubmit)
            assertThat(expectMostRecentItem().results).isEqualTo(SearchResults.Empty)
        }
    }

    @Test
    fun `a failed search shows the error, is not saved, and retry runs it again`() = runTest {
        repository.searchResult = Result.Error(DataError.Network.NO_INTERNET)
        val viewModel = createViewModel()

        viewModel.state.test {
            viewModel.onAction(SearchAction.OnQueryChange("memory"))
            viewModel.onAction(SearchAction.OnSubmit)
            val failed = expectMostRecentItem()
            assertThat(failed.results).isEqualTo(
                SearchResults.Error(UiText.StringResource(DesignSystemR.string.error_no_internet)),
            )
            assertThat(failed.recentSearches).isEmpty()

            repository.searchResult = Result.Success(listOf(hit))
            viewModel.onAction(SearchAction.OnRetry)
            assertThat(expectMostRecentItem().results).isInstanceOf<SearchResults.Content>()
        }
        assertThat(repository.searches).containsExactly("memory", "memory")
    }

    @Test
    fun `the last search wins when an earlier one finishes later`() = runTest {
        val slow = CompletableDeferred<Unit>()
        repository.gates["first"] = slow
        repository.resultsByQuery["first"] = Result.Success(listOf(hit.copy(chunkId = "old")))
        repository.resultsByQuery["second"] = Result.Success(listOf(hit.copy(chunkId = "new")))
        val viewModel = createViewModel()

        viewModel.state.test {
            viewModel.onAction(SearchAction.OnRecentClick("first"))
            viewModel.onAction(SearchAction.OnRecentClick("second"))
            slow.complete(Unit)

            val state = expectMostRecentItem()
            assertThat(state.submittedQuery).isEqualTo("second")
            val content = state.results as SearchResults.Content
            assertThat(content.groups.single().passages.single().chunkId).isEqualTo("new")
        }
        assertThat(repository.recents.value).containsExactly("second")
    }

    @Test
    fun `tapping a recent search fills the field and runs it`() = runTest {
        repository.recents.value = listOf("enzyme inhibition")
        val viewModel = createViewModel()

        viewModel.state.test {
            viewModel.onAction(SearchAction.OnRecentClick("enzyme inhibition"))
            val state = expectMostRecentItem()
            assertThat(state.query).isEqualTo("enzyme inhibition")
            assertThat(state.isShowingResults).isTrue()
        }
        assertThat(repository.searches).containsExactly("enzyme inhibition")
    }

    @Test
    fun `recents can be removed one by one or cleared`() = runTest {
        repository.recents.value = listOf("a", "b", "c")
        val viewModel = createViewModel()

        viewModel.state.test {
            viewModel.onAction(SearchAction.OnRemoveRecent("b"))
            assertThat(expectMostRecentItem().recentSearches).containsExactly("a", "c")

            viewModel.onAction(SearchAction.OnClearRecents)
            assertThat(expectMostRecentItem().recentSearches).isEmpty()
        }
    }

    @Test
    fun `back returns to recent searches and drops a search still loading`() = runTest {
        repository.gates["memory"] = CompletableDeferred()
        val savedState = SavedStateHandle()
        val viewModel = createViewModel(savedState)

        viewModel.state.test {
            viewModel.onAction(SearchAction.OnQueryChange("memory"))
            viewModel.onAction(SearchAction.OnSubmit)
            viewModel.onAction(SearchAction.OnBackClick)

            val state = expectMostRecentItem()
            assertThat(state.isShowingResults).isFalse()
            assertThat(state.query).isEqualTo("")
            assertThat(state.results).isEqualTo(SearchResults.Idle)
        }
        assertThat(savedState.get<String>("search_submitted")).isNull()
        assertThat(repository.recents.value).isEmpty()
    }

    @Test
    fun `after process death the last search runs again`() = runTest {
        repository.searchResult = Result.Success(listOf(hit))
        val first = SavedStateHandle()
        val viewModel = createViewModel(first)
        viewModel.onAction(SearchAction.OnQueryChange("memory"))
        viewModel.onAction(SearchAction.OnSubmit)

        val restored = SavedStateHandle(first.keys().associateWith { first.get<Any>(it) })
        val recreated = createViewModel(restored)

        recreated.state.test {
            val state = expectMostRecentItem()
            assertThat(state.submittedQuery).isEqualTo("memory")
            assertThat(state.query).isEqualTo("memory")
            assertThat(state.results).isInstanceOf<SearchResults.Content>()
        }
        assertThat(repository.searches).containsExactly("memory", "memory")
    }
}
