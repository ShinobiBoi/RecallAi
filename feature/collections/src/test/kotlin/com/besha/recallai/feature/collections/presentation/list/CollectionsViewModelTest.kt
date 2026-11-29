package com.besha.recallai.feature.collections.presentation.list

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import assertk.assertions.prop
import com.besha.recallai.core.designsystem.util.UiText
import com.besha.recallai.core.domain.usecase.CreateCollectionUseCase
import com.besha.recallai.core.domain.usecase.GetRelativeTimeUseCase
import com.besha.recallai.core.domain.usecase.ObserveCollectionsUseCase
import com.besha.recallai.core.domain.usecase.RefreshCollectionsUseCase
import com.besha.recallai.core.domain.usecase.ValidateCollectionNameUseCase
import com.besha.recallai.core.domain.util.DataError
import com.besha.recallai.core.domain.util.Result
import com.besha.recallai.core.model.Collection
import com.besha.recallai.core.testing.FakeCollectionRepository
import com.besha.recallai.core.testing.MainDispatcherExtension
import com.besha.recallai.feature.collections.domain.usecase.DeleteCollectionUseCase
import com.besha.recallai.feature.collections.domain.usecase.RenameCollectionUseCase
import com.besha.recallai.feature.collections.presentation.ARG_CREATE_NEW
import com.besha.recallai.feature.collections.presentation.NameDialogUi
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import com.besha.recallai.core.designsystem.R as DesignSystemR

/**
 * Break vectors: a duplicate name in another case, a name that is only spaces, renaming to its own name,
 * a network failure while creating (the typed name must survive), double confirm, process death with the
 * dialog open, the Library's "New collection" opening the dialog only once, and delete needing a confirm.
 */
class CollectionsViewModelTest {

    @JvmField
    @RegisterExtension
    val mainDispatcher = MainDispatcherExtension()

    private val repository = FakeCollectionRepository()
    private val clock = Clock.fixed(Instant.parse("2026-11-28T12:00:00Z"), ZoneOffset.UTC)

    private fun createViewModel(savedState: SavedStateHandle = SavedStateHandle()) = CollectionsViewModel(
        savedStateHandle = savedState,
        observeCollections = ObserveCollectionsUseCase(repository),
        refreshCollections = RefreshCollectionsUseCase(repository),
        createCollection = CreateCollectionUseCase(repository, ValidateCollectionNameUseCase()),
        renameCollection = RenameCollectionUseCase(repository, ValidateCollectionNameUseCase()),
        deleteCollection = DeleteCollectionUseCase(repository),
        getRelativeTime = GetRelativeTimeUseCase(clock),
    )

    private fun existing() {
        repository.collections.value = listOf(Collection("a", "Subject A", listOf("d1", "d2"), 0, 1))
    }

    @Test
    fun `lists collections after the first refresh, with their document counts`() = runTest {
        existing()
        val viewModel = createViewModel()
        viewModel.state.test {
            val state = expectMostRecentItem()
            assertThat(state.isLoading).isFalse()
            assertThat(state.collections.map { it.name to it.documentCount }).containsExactly("Subject A" to 2)
        }
        assertThat(repository.refreshCalls).isEqualTo(1)
    }

    @Test
    fun `empty after the refresh shows the empty state`() = runTest {
        createViewModel().state.test { assertThat(expectMostRecentItem().isEmpty).isTrue() }
    }

    @Test
    fun `creating trims the name and opens the new collection`() = runTest {
        val viewModel = createViewModel()
        viewModel.events.test {
            viewModel.onAction(CollectionsAction.OnNewClick)
            viewModel.onAction(CollectionsAction.OnNameChange("  Subject B "))
            viewModel.onAction(CollectionsAction.OnNameConfirm)
            assertThat(awaitItem()).isEqualTo(CollectionsEvent.OpenCollection("c1"))
        }
        assertThat(repository.created).containsExactly("Subject B")
        viewModel.state.test { assertThat(expectMostRecentItem().nameDialog).isNull() }
    }

    @Test
    fun `a duplicate in another case stays in the dialog and clears when the name changes`() = runTest {
        existing()
        val viewModel = createViewModel()
        viewModel.state.test {
            viewModel.onAction(CollectionsAction.OnNewClick)
            viewModel.onAction(CollectionsAction.OnNameChange("subject a"))
            viewModel.onAction(CollectionsAction.OnNameConfirm)
            assertThat(expectMostRecentItem().nameDialog).isNotNull()
                .prop(NameDialogUi::error).isEqualTo(UiText.StringResource(DesignSystemR.string.collection_name_duplicate))

            viewModel.onAction(CollectionsAction.OnNameChange("subject ab"))
            assertThat(expectMostRecentItem().nameDialog?.error).isNull()
        }
        assertThat(repository.created).isEmpty()
    }

    @Test
    fun `a network failure keeps the dialog and the typed name`() = runTest {
        repository.failure = DataError.Network.NO_INTERNET
        val viewModel = createViewModel()
        viewModel.events.test {
            viewModel.onAction(CollectionsAction.OnNewClick)
            viewModel.onAction(CollectionsAction.OnNameChange("Subject B"))
            viewModel.onAction(CollectionsAction.OnNameConfirm)
            assertThat(awaitItem()).isEqualTo(
                CollectionsEvent.ShowMessage(UiText.StringResource(DesignSystemR.string.error_no_internet)),
            )
        }
        viewModel.state.test {
            val dialog = expectMostRecentItem().nameDialog
            assertThat(dialog?.name).isEqualTo("Subject B")
            assertThat(dialog?.isSaving).isEqualTo(false)
            assertThat(dialog?.error).isNull()
        }
    }

    @Test
    fun `renaming to its own name in another case is allowed`() = runTest {
        existing()
        val viewModel = createViewModel()
        viewModel.state.test {
            expectMostRecentItem()
            viewModel.onAction(CollectionsAction.OnRenameClick("a"))
            assertThat(expectMostRecentItem().nameDialog).isEqualTo(NameDialogUi(renamingId = "a", name = "Subject A"))
            viewModel.onAction(CollectionsAction.OnNameChange("SUBJECT A"))
            viewModel.onAction(CollectionsAction.OnNameConfirm)
            assertThat(expectMostRecentItem().collections.single().name).isEqualTo("SUBJECT A")
        }
        assertThat(repository.renamed).containsExactly("a" to "SUBJECT A")
    }

    @Test
    fun `delete asks first and deletes only on confirm`() = runTest {
        existing()
        val viewModel = createViewModel()
        viewModel.state.test {
            expectMostRecentItem()
            viewModel.onAction(CollectionsAction.OnDeleteClick("a"))
            assertThat(expectMostRecentItem().deleteTarget?.name).isEqualTo("Subject A")
            viewModel.onAction(CollectionsAction.OnDeleteDismiss)
            assertThat(repository.deleted).isEmpty()

            viewModel.onAction(CollectionsAction.OnDeleteClick("a"))
            viewModel.onAction(CollectionsAction.OnDeleteConfirm)
            assertThat(expectMostRecentItem().collections).isEmpty()
        }
        assertThat(repository.deleted).containsExactly("a")
    }

    @Test
    fun `the Library's New collection opens the dialog once, and the typed name survives process death`() = runTest {
        val savedState = SavedStateHandle(mapOf(ARG_CREATE_NEW to true))
        val viewModel = createViewModel(savedState)
        viewModel.onAction(CollectionsAction.OnNameChange("Half typ"))

        val restored = createViewModel(SavedStateHandle(savedState.keys().associateWith { savedState.get<Any>(it) }))
        restored.state.test {
            assertThat(expectMostRecentItem().nameDialog).isEqualTo(NameDialogUi(renamingId = null, name = "Half typ"))
        }

        viewModel.onAction(CollectionsAction.OnNameDismiss)
        val afterDismiss = createViewModel(SavedStateHandle(savedState.keys().associateWith { savedState.get<Any>(it) }))
        afterDismiss.state.test { assertThat(expectMostRecentItem().nameDialog).isNull() }
    }

    @Test
    fun `a refresh failure is reported but cached collections still show`() = runTest {
        existing()
        repository.refreshResult = Result.Error(DataError.Network.NO_INTERNET)
        val viewModel = createViewModel()
        viewModel.events.test {
            assertThat(awaitItem()).isEqualTo(
                CollectionsEvent.ShowMessage(UiText.StringResource(DesignSystemR.string.error_no_internet)),
            )
        }
        viewModel.state.test { assertThat(expectMostRecentItem().collections.size).isEqualTo(1) }
    }
}
