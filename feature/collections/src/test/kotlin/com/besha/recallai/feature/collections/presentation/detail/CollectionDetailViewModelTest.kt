package com.besha.recallai.feature.collections.presentation.detail

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import com.besha.recallai.core.designsystem.util.UiText
import com.besha.recallai.core.domain.usecase.ValidateCollectionNameUseCase
import com.besha.recallai.core.domain.util.DataError
import com.besha.recallai.core.model.Collection
import com.besha.recallai.core.model.Document
import com.besha.recallai.core.model.DocumentStatus
import com.besha.recallai.core.testing.FakeCollectionRepository
import com.besha.recallai.core.testing.FakeDocumentRepository
import com.besha.recallai.core.testing.MainDispatcherExtension
import com.besha.recallai.feature.collections.domain.usecase.AddDocumentsToCollectionUseCase
import com.besha.recallai.feature.collections.domain.usecase.DeleteCollectionUseCase
import com.besha.recallai.feature.collections.domain.usecase.ObserveCollectionUseCase
import com.besha.recallai.feature.collections.domain.usecase.ObserveDocumentsUseCase
import com.besha.recallai.feature.collections.domain.usecase.RemoveDocumentFromCollectionUseCase
import com.besha.recallai.feature.collections.domain.usecase.RenameCollectionUseCase
import com.besha.recallai.feature.collections.presentation.ARG_COLLECTION_ID
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension
import com.besha.recallai.core.designsystem.R as DesignSystemR

/**
 * Break vectors: a member document that was deleted from the library, a collection with only processing
 * documents (Ask must be off), failed documents in the picker, confirming an empty selection, a failed add
 * (the selection must survive), and the collection being deleted (here or elsewhere) while open.
 */
class CollectionDetailViewModelTest {

    @JvmField
    @RegisterExtension
    val mainDispatcher = MainDispatcherExtension()

    private val collections = FakeCollectionRepository()
    private val documents = FakeDocumentRepository()

    private fun doc(id: String, status: DocumentStatus = DocumentStatus.READY) = Document(
        id = id,
        title = "Doc $id",
        fileName = "$id.pdf",
        sizeBytes = 1,
        pageCount = 3,
        status = status,
        progress = 0,
        createdAtMillis = 0,
    )

    private fun createViewModel() = CollectionDetailViewModel(
        savedStateHandle = SavedStateHandle(mapOf(ARG_COLLECTION_ID to "a")),
        observeCollection = ObserveCollectionUseCase(collections),
        observeDocuments = ObserveDocumentsUseCase(documents),
        addDocuments = AddDocumentsToCollectionUseCase(collections),
        removeDocument = RemoveDocumentFromCollectionUseCase(collections),
        renameCollection = RenameCollectionUseCase(collections, ValidateCollectionNameUseCase()),
        deleteCollection = DeleteCollectionUseCase(collections),
    )

    @BeforeEach
    fun setUp() = runTest {
        documents.emitDocuments(
            listOf(doc("d1"), doc("d2", DocumentStatus.EMBEDDING), doc("d3"), doc("d4", DocumentStatus.FAILED)),
        )
        collections.collections.value = listOf(Collection("a", "Subject A", listOf("d2", "gone"), 0, 1))
    }

    @Test
    fun `shows cached members only, and Ask stays off until one is ready`() = runTest {
        createViewModel().state.test {
            val state = expectMostRecentItem()
            assertThat(state.name).isEqualTo("Subject A")
            assertThat(state.documents.map { it.id }).containsExactly("d2")
            assertThat(state.canAsk).isFalse()
            assertThat(state.canSearch).isTrue()
            // Not members, and failed documents can't be added.
            assertThat(state.pickable.map { it.id }).containsExactly("d1", "d3")
        }
    }

    @Test
    fun `picked documents are added and the sheet closes`() = runTest {
        val viewModel = createViewModel()
        viewModel.state.test {
            viewModel.onAction(CollectionDetailAction.OnAddDocumentsClick)
            viewModel.onAction(CollectionDetailAction.OnPickerToggle("d1"))
            viewModel.onAction(CollectionDetailAction.OnPickerToggle("d3"))
            viewModel.onAction(CollectionDetailAction.OnPickerToggle("d3"))
            viewModel.onAction(CollectionDetailAction.OnPickerConfirm)
            val state = expectMostRecentItem()
            assertThat(state.isPickerVisible).isFalse()
            assertThat(state.documents.map { it.id }).containsExactly("d1", "d2")
            assertThat(state.canAsk).isTrue()
        }
    }

    @Test
    fun `confirming nothing just closes the sheet`() = runTest {
        val viewModel = createViewModel()
        viewModel.state.test {
            viewModel.onAction(CollectionDetailAction.OnAddDocumentsClick)
            viewModel.onAction(CollectionDetailAction.OnPickerConfirm)
            assertThat(expectMostRecentItem().isPickerVisible).isFalse()
        }
        assertThat(collections.collections.value.single().documentIds).containsExactly("d2", "gone")
    }

    @Test
    fun `a failed add keeps the sheet and the selection, and says why`() = runTest {
        collections.failure = DataError.Network.NO_INTERNET
        val viewModel = createViewModel()
        viewModel.events.test {
            viewModel.onAction(CollectionDetailAction.OnAddDocumentsClick)
            viewModel.onAction(CollectionDetailAction.OnPickerToggle("d1"))
            viewModel.onAction(CollectionDetailAction.OnPickerConfirm)
            assertThat(awaitItem()).isEqualTo(
                CollectionDetailEvent.ShowMessage(UiText.StringResource(DesignSystemR.string.error_no_internet)),
            )
        }
        viewModel.state.test {
            val state = expectMostRecentItem()
            assertThat(state.isPickerVisible).isTrue()
            assertThat(state.pickerSelection).isEqualTo(setOf("d1"))
            assertThat(state.isAdding).isFalse()
        }
    }

    @Test
    fun `removing takes the document out of the collection only`() = runTest {
        val viewModel = createViewModel()
        viewModel.state.test {
            expectMostRecentItem()
            viewModel.onAction(CollectionDetailAction.OnRemoveDocument("d2"))
            assertThat(expectMostRecentItem().documents).isEmpty()
        }
        assertThat(documents.deleted).isEmpty()
    }

    @Test
    fun `deleting the collection closes the screen`() = runTest {
        val viewModel = createViewModel()
        viewModel.events.test {
            viewModel.state.test {
                expectMostRecentItem()
                viewModel.onAction(CollectionDetailAction.OnDeleteClick)
                viewModel.onAction(CollectionDetailAction.OnDeleteConfirm)
                cancelAndIgnoreRemainingEvents()
            }
            assertThat(awaitItem()).isEqualTo(CollectionDetailEvent.Close)
        }
        assertThat(collections.deleted).containsExactly("a")
    }
}
