package com.besha.recallai.feature.detail.presentation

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
import com.besha.recallai.core.designsystem.util.UiText
import com.besha.recallai.core.domain.usecase.CreateCollectionUseCase
import com.besha.recallai.core.domain.usecase.GetQuestionSuggestionsUseCase
import com.besha.recallai.core.domain.usecase.GetRelativeTimeUseCase
import com.besha.recallai.core.domain.usecase.ObserveChatThreadUseCase
import com.besha.recallai.core.domain.usecase.ObserveCollectionsUseCase
import com.besha.recallai.core.domain.usecase.RetryProcessingUseCase
import com.besha.recallai.core.domain.usecase.SyncProcessingUpdatesUseCase
import com.besha.recallai.core.domain.usecase.ValidateCollectionNameUseCase
import com.besha.recallai.core.domain.util.DataError
import com.besha.recallai.core.domain.util.Result
import com.besha.recallai.core.model.ChatMessage
import com.besha.recallai.core.model.ChatMessageStatus
import com.besha.recallai.core.model.ChatRole
import com.besha.recallai.core.model.ChatScope
import com.besha.recallai.core.model.Collection
import com.besha.recallai.core.model.Document
import com.besha.recallai.core.model.DocumentError
import com.besha.recallai.core.model.DocumentStatus
import com.besha.recallai.core.testing.FakeChatRepository
import com.besha.recallai.core.testing.FakeCollectionRepository
import com.besha.recallai.core.testing.FakeDocumentRepository
import com.besha.recallai.core.testing.MainDispatcherExtension
import com.besha.recallai.feature.detail.domain.usecase.DeleteDocumentUseCase
import com.besha.recallai.feature.detail.domain.usecase.GenerateSummaryUseCase
import com.besha.recallai.feature.detail.domain.usecase.GetLocalDateUseCase
import com.besha.recallai.feature.detail.domain.usecase.ObserveDocumentUseCase
import com.besha.recallai.feature.detail.domain.usecase.SetDocumentCollectionsUseCase
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import com.besha.recallai.core.designsystem.R as DesignSystemR

/*
 * Break vectors: the document appearing late (session restore) or never, being deleted while open,
 * processing → ready live, other documents changing, a double Retry tap, a Retry that fails, and live
 * sync only while the state is observed. M4: the tab surviving process death, a double tap on Generate
 * summary, delete confirm/dismiss, a double confirm sending one delete, a failed delete keeping the
 * screen, and a successful delete leaving it.
 */
class DetailViewModelTest {

    @JvmField
    @RegisterExtension
    val mainDispatcher = MainDispatcherExtension()

    private val repository = FakeDocumentRepository()
    private val chats = FakeChatRepository()
    private val collections = FakeCollectionRepository()
    private val clock = Clock.fixed(Instant.parse("2026-11-27T12:00:00Z"), ZoneOffset.UTC)
    private var savedState = SavedStateHandle(mapOf(DetailRoute.ARG_DOCUMENT_ID to "1"))

    private fun createViewModel(id: String = "1") = DetailViewModel(
        savedStateHandle = if (id == "1") savedState else SavedStateHandle(mapOf(DetailRoute.ARG_DOCUMENT_ID to id)),
        observeDocument = ObserveDocumentUseCase(repository),
        retryProcessing = RetryProcessingUseCase(repository),
        syncProcessingUpdates = SyncProcessingUpdatesUseCase(repository),
        generateSummary = GenerateSummaryUseCase(repository),
        deleteDocument = DeleteDocumentUseCase(repository),
        getRelativeTime = GetRelativeTimeUseCase(clock),
        getLocalDate = GetLocalDateUseCase(clock),
        observeChatThread = ObserveChatThreadUseCase(chats),
        getSuggestions = GetQuestionSuggestionsUseCase(),
        observeCollections = ObserveCollectionsUseCase(collections),
        createCollection = CreateCollectionUseCase(collections, ValidateCollectionNameUseCase()),
        setDocumentCollections = SetDocumentCollectionsUseCase(collections),
    )

    private fun document(
        id: String = "1",
        status: DocumentStatus,
        progress: Int = 0,
        error: DocumentError? = null,
    ) = Document(
        id = id,
        title = "Doc $id",
        fileName = "$id.pdf",
        sizeBytes = 1,
        pageCount = 10,
        status = status,
        progress = progress,
        createdAtMillis = 0,
        error = error,
    )

    @Test
    fun `shows loading until the document is cached, then follows it to ready`() = runTest {
        val viewModel = createViewModel()

        viewModel.state.test {
            assertThat(awaitItem().content).isEqualTo(DetailContent.Loading)

            repository.emitDocuments(listOf(document(status = DocumentStatus.EMBEDDING, progress = 40)))
            val processing = awaitItem()
            assertThat(processing.title).isEqualTo("Doc 1")
            assertThat((processing.content as DetailContent.Processing).percent).isEqualTo(40)

            repository.emitDocuments(listOf(document(status = DocumentStatus.READY)))
            assertThat(awaitItem().content).isInstanceOf<DetailContent.Ready>()
        }
    }

    @Test
    fun `the collection sheet starts from the memberships and Done saves the ticks`() = runTest {
        repository.emitDocuments(listOf(document(status = DocumentStatus.READY)))
        collections.collections.value = listOf(
            Collection("a", "Biology", listOf("1"), 0, 1),
            Collection("b", "Algebra", emptyList(), 0, 2),
        )
        val viewModel = createViewModel()
        viewModel.state.test {
            assertThat(expectMostRecentItem().memberCollections.map { it.name }).containsExactly("Biology")

            viewModel.onAction(DetailAction.OnCollectionsClick)
            assertThat(expectMostRecentItem().collectionsSelection).isEqualTo(setOf("a"))
            viewModel.onAction(DetailAction.OnCollectionToggle("a"))
            viewModel.onAction(DetailAction.OnCollectionToggle("b"))
            viewModel.onAction(DetailAction.OnCollectionsConfirm)

            val saved = expectMostRecentItem()
            assertThat(saved.isCollectionsSheetVisible).isFalse()
            assertThat(saved.memberCollections.map { it.name }).containsExactly("Algebra")
        }
    }

    @Test
    fun `a failed save keeps the sheet and its ticks open`() = runTest {
        repository.emitDocuments(listOf(document(status = DocumentStatus.READY)))
        collections.collections.value = listOf(Collection("a", "Biology", emptyList(), 0, 1))
        collections.failure = DataError.Network.NO_INTERNET
        val viewModel = createViewModel()
        viewModel.state.test {
            viewModel.onAction(DetailAction.OnCollectionsClick)
            viewModel.onAction(DetailAction.OnCollectionToggle("a"))
            viewModel.onAction(DetailAction.OnCollectionsConfirm)
            val state = expectMostRecentItem()
            assertThat(state.isCollectionsSheetVisible).isTrue()
            assertThat(state.collectionsSelection).isEqualTo(setOf("a"))
            assertThat(state.memberCollections).isEmpty()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a new collection from the sheet starts ticked, and a duplicate name stays in the dialog`() = runTest {
        repository.emitDocuments(listOf(document(status = DocumentStatus.READY)))
        collections.collections.value = listOf(Collection("a", "Biology", emptyList(), 0, 1))
        val viewModel = createViewModel()
        viewModel.state.test {
            viewModel.onAction(DetailAction.OnCollectionsClick)
            viewModel.onAction(DetailAction.OnNewCollectionClick)
            viewModel.onAction(DetailAction.OnNewCollectionNameChange(" biology "))
            viewModel.onAction(DetailAction.OnNewCollectionConfirm)
            assertThat(expectMostRecentItem().newCollectionDialog?.error)
                .isEqualTo(UiText.StringResource(DesignSystemR.string.collection_name_duplicate))

            viewModel.onAction(DetailAction.OnNewCollectionNameChange("Subject A"))
            viewModel.onAction(DetailAction.OnNewCollectionConfirm)
            val state = expectMostRecentItem()
            assertThat(state.newCollectionDialog).isNull()
            val created = collections.collections.value.single { it.name == "Subject A" }
            assertThat(state.collectionsSelection).isEqualTo(setOf(created.id))
            // Nothing is saved for the document until Done.
            assertThat(created.documentIds).isEmpty()
        }
    }

    @Test
    fun `a document that never appears does not close the screen`() = runTest {
        val viewModel = createViewModel(id = "missing")

        viewModel.events.test {
            viewModel.state.test {
                repository.emitDocuments(listOf(document(id = "other", status = DocumentStatus.READY)))
                assertThat(expectMostRecentItem().content).isEqualTo(DetailContent.Loading)
            }
            expectNoEvents()
        }
    }

    @Test
    fun `deleting the open document closes the screen once`() = runTest {
        repository.emitDocuments(listOf(document(status = DocumentStatus.READY)))
        val viewModel = createViewModel()

        viewModel.events.test {
            viewModel.state.test {
                expectMostRecentItem()
                repository.emitDocuments(emptyList())
                repository.emitDocuments(emptyList())
                cancelAndIgnoreRemainingEvents()
            }
            assertThat(awaitItem()).isEqualTo(DetailEvent.DocumentGone)
            expectNoEvents()
        }
    }

    @Test
    fun `a second retry tap while the first is running is ignored`() = runTest {
        repository.retryGate = CompletableDeferred()
        repository.emitDocuments(listOf(document(status = DocumentStatus.FAILED, error = DocumentError.NO_TEXT)))
        val viewModel = createViewModel()

        viewModel.state.test {
            viewModel.onAction(DetailAction.OnRetryClick)
            viewModel.onAction(DetailAction.OnRetryClick)
            assertThat(repository.retried).containsExactly("1")
            assertThat(expectMostRecentItem().isRetrying).isTrue()

            repository.retryGate!!.complete(Unit)
            assertThat(awaitItem().isRetrying).isFalse()
        }
    }

    @Test
    fun `a failed retry shows a message`() = runTest {
        repository.retryResult = Result.Error(DataError.Network.SERVER_ERROR)
        repository.emitDocuments(listOf(document(status = DocumentStatus.FAILED, error = DocumentError.EMBED_FAILED)))
        val viewModel = createViewModel()

        viewModel.events.test {
            viewModel.onAction(DetailAction.OnRetryClick)
            val event = awaitItem() as DetailEvent.ShowMessage
            assertThat(event.message).isEqualTo(UiText.StringResource(DesignSystemR.string.error_server))
        }
    }

    @Test
    fun `live sync runs only while the state is observed`() = runTest {
        val viewModel = createViewModel()

        viewModel.state.test {
            awaitItem()
            assertThat(repository.isSyncing).isTrue()
        }
        advanceTimeBy(5_001)
        assertThat(repository.isSyncing).isFalse()
    }

    @Test
    fun `ready shows the added date from the clock's zone`() = runTest {
        repository.emitDocuments(listOf(document(status = DocumentStatus.READY)))
        val viewModel = createViewModel()

        viewModel.state.test {
            val ready = expectMostRecentItem().content as DetailContent.Ready
            assertThat(ready.info.addedOn).isEqualTo(LocalDate.of(1970, 1, 1))
        }
    }

    @Test
    fun `the selected tab survives process death`() = runTest {
        repository.emitDocuments(listOf(document(status = DocumentStatus.READY)))
        val first = createViewModel()
        first.onAction(DetailAction.OnTabSelect(DetailTab.DETAILS))

        val restored = createViewModel() // same SavedStateHandle
        restored.state.test {
            assertThat(expectMostRecentItem().selectedTab).isEqualTo(DetailTab.DETAILS)
        }
    }

    @Test
    fun `a failed summary request shows a message`() = runTest {
        repository.generateSummaryResult = Result.Error(DataError.Network.NO_INTERNET)
        repository.emitDocuments(listOf(document(status = DocumentStatus.READY)))
        val viewModel = createViewModel()

        viewModel.events.test {
            viewModel.onAction(DetailAction.OnGenerateSummaryClick)
            assertThat(awaitItem()).isInstanceOf<DetailEvent.ShowMessage>()
        }
        assertThat(repository.summaryRequests).containsExactly("1")
    }

    @Test
    fun `delete asks first, and dismiss deletes nothing`() = runTest {
        repository.emitDocuments(listOf(document(status = DocumentStatus.READY)))
        val viewModel = createViewModel()

        viewModel.state.test {
            viewModel.onAction(DetailAction.OnDeleteClick)
            assertThat(expectMostRecentItem().isDeleteDialogVisible).isTrue()
            viewModel.onAction(DetailAction.OnDeleteDismiss)
            assertThat(awaitItem().isDeleteDialogVisible).isFalse()
        }
        assertThat(repository.deleted).isEmpty()
    }

    @Test
    fun `a double confirm sends one delete and success leaves the screen`() = runTest {
        repository.deleteGate = CompletableDeferred()
        repository.emitDocuments(listOf(document(status = DocumentStatus.READY)))
        val viewModel = createViewModel()

        viewModel.events.test {
            viewModel.state.test {
                viewModel.onAction(DetailAction.OnDeleteClick)
                viewModel.onAction(DetailAction.OnDeleteConfirm)
                viewModel.onAction(DetailAction.OnDeleteConfirm)
                val deleting = expectMostRecentItem()
                assertThat(deleting.isDeleting).isTrue()
                assertThat(deleting.isDeleteDialogVisible).isFalse()
                repository.deleteGate!!.complete(Unit)
                cancelAndIgnoreRemainingEvents()
            }
            assertThat(awaitItem()).isEqualTo(DetailEvent.DocumentGone)
        }
        assertThat(repository.deleted).containsExactly("1")
    }

    @Test
    fun `a failed delete keeps the screen and shows a message`() = runTest {
        repository.deleteResult = Result.Error(DataError.Network.NO_INTERNET)
        repository.emitDocuments(listOf(document(status = DocumentStatus.READY)))
        val viewModel = createViewModel()

        viewModel.events.test {
            viewModel.state.test {
                viewModel.onAction(DetailAction.OnDeleteConfirm)
                assertThat(expectMostRecentItem().isDeleting).isFalse()
                cancelAndIgnoreRemainingEvents()
            }
            assertThat(awaitItem()).isInstanceOf<DetailEvent.ShowMessage>()
            expectNoEvents()
        }
    }

    @Test
    fun `the Ask tab counts the saved thread and clears its input once sent`() = runTest {
        chats.setThread(
            ChatScope.Document("1"),
            listOf(
                ChatMessage("m1", ChatRole.USER, "Why?", emptyList(), ChatMessageStatus.ANSWERED, 1),
                ChatMessage("m2", ChatRole.ASSISTANT, "Because [1].", emptyList(), ChatMessageStatus.ANSWERED, 2),
            ),
        )
        val viewModel = createViewModel()
        viewModel.state.test {
            repository.emitDocuments(listOf(document(status = DocumentStatus.READY)))
            assertThat(expectMostRecentItem().chatMessageCount).isEqualTo(2)

            viewModel.onAction(DetailAction.OnAskInputChange("What is spacing?"))
            assertThat(expectMostRecentItem().askInput).isEqualTo("What is spacing?")
            viewModel.onAction(DetailAction.OnAskSent)
            assertThat(expectMostRecentItem().askInput).isEqualTo("")
        }
    }
}
