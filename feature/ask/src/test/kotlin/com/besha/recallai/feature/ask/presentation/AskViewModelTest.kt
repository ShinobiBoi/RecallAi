package com.besha.recallai.feature.ask.presentation

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isInstanceOf
import assertk.assertions.isTrue
import com.besha.recallai.core.designsystem.util.UiText
import com.besha.recallai.core.domain.usecase.GetQuestionSuggestionsUseCase
import com.besha.recallai.core.domain.usecase.ObserveChatThreadUseCase
import com.besha.recallai.core.domain.usecase.ObserveCollectionsUseCase
import com.besha.recallai.core.domain.usecase.RefreshCollectionsUseCase
import com.besha.recallai.core.domain.util.DataError
import com.besha.recallai.core.domain.util.Result
import com.besha.recallai.core.model.ChatMessage
import com.besha.recallai.core.model.ChatMessageStatus
import com.besha.recallai.core.model.ChatRole
import com.besha.recallai.core.model.ChatScope
import com.besha.recallai.core.model.ChatStreamEvent
import com.besha.recallai.core.model.Collection
import com.besha.recallai.core.model.Document
import com.besha.recallai.core.model.DocumentStatus
import com.besha.recallai.core.model.MarkedSegment
import com.besha.recallai.core.model.QuestionSuggestion
import com.besha.recallai.core.testing.FakeChatRepository
import com.besha.recallai.core.testing.FakeCollectionRepository
import com.besha.recallai.core.testing.FakeDocumentRepository
import com.besha.recallai.core.testing.MainDispatcherExtension
import com.besha.recallai.feature.ask.domain.usecase.AskQuestionUseCase
import com.besha.recallai.feature.ask.domain.usecase.ObserveLibraryUseCase
import com.besha.recallai.feature.ask.domain.usecase.RefreshChatUseCase
import com.besha.recallai.feature.ask.domain.usecase.StartNewChatUseCase
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension
import com.besha.recallai.core.designsystem.R as DesignSystemR

/*
 * Break vectors: tokens arriving split mid-marker, a second send while an answer streams, a stream that
 * ends without a result, a failure the server never saw vs one it saved, a scope change mid-answer,
 * process death (scope, input, and the one-time initial question), blank input, New chat failing offline.
 */
class AskViewModelTest {

    @JvmField
    @RegisterExtension
    val mainDispatcher = MainDispatcherExtension()

    private val chats = FakeChatRepository()
    private val documents = FakeDocumentRepository()
    private val collections = FakeCollectionRepository()

    private fun doc(id: String) = Document(
        id = id,
        title = "Doc $id",
        fileName = "$id.pdf",
        sizeBytes = 1,
        pageCount = 12,
        status = DocumentStatus.READY,
        progress = 100,
        createdAtMillis = id.length.toLong(),
    )

    private fun message(id: String, role: ChatRole, content: String, status: ChatMessageStatus = ChatMessageStatus.ANSWERED) =
        ChatMessage(id, role, content, emptyList(), status, createdAtMillis = 0)

    private fun createViewModel(savedState: SavedStateHandle = SavedStateHandle()) = AskViewModel(
        savedStateHandle = savedState,
        observeChatThread = ObserveChatThreadUseCase(chats),
        observeLibrary = ObserveLibraryUseCase(documents),
        observeCollections = ObserveCollectionsUseCase(collections),
        refreshCollections = RefreshCollectionsUseCase(collections),
        getSuggestions = GetQuestionSuggestionsUseCase(),
        askQuestion = AskQuestionUseCase(chats),
        refreshChat = RefreshChatUseCase(chats),
        startNewChat = StartNewChatUseCase(chats),
    )

    @BeforeEach
    fun setUp() = runTest {
        documents.emitDocuments(listOf(doc("d1"), doc("d22")))
    }

    @Test
    fun `starts on the Everything thread, refreshes it and suggests questions`() = runTest {
        val viewModel = createViewModel()
        viewModel.state.test {
            val state = expectMostRecentItem()
            assertThat(state.scope).isEqualTo(ChatScope.Everything)
            assertThat(state.readyDocumentCount).isEqualTo(2)
            assertThat(state.suggestions.isNotEmpty()).isTrue()
        }
        assertThat(chats.refreshed).containsExactly(ChatScope.Everything)
    }

    @Test
    fun `tokens append in order, markers become segments, and a second send waits`() = runTest {
        val viewModel = createViewModel()
        viewModel.state.test {
            viewModel.onAction(AskAction.OnInputChange("  Why space reviews? "))
            viewModel.onAction(AskAction.OnSend)
            val stream = chats.streams.single()
            stream.send(ChatStreamEvent.Started(sourceCount = 6))
            stream.send(ChatStreamEvent.Token("Spacing works ["))
            stream.send(ChatStreamEvent.Token("1]."))

            val streaming = expectMostRecentItem()
            assertThat(streaming.input).isEqualTo("")
            assertThat(streaming.isAnswering).isTrue()
            val item = streaming.items.last() as ChatItemUi.Streaming
            assertThat(item.sourceCount).isEqualTo(6)
            assertThat(item.segments).containsExactly(
                MarkedSegment.Text("Spacing works "),
                MarkedSegment.Marker(1),
                MarkedSegment.Text("."),
            )

            viewModel.onAction(AskAction.OnSuggestionClick("Another question"))
            assertThat(chats.asked).containsExactly(ChatScope.Everything to "Why space reviews?")

            stream.send(ChatStreamEvent.Answered(message("a1", ChatRole.ASSISTANT, "Spacing works [1].")))
            stream.close()
            assertThat(expectMostRecentItem().isAnswering).isFalse()
        }
    }

    @Test
    fun `blank input sends nothing`() = runTest {
        val viewModel = createViewModel()
        viewModel.onAction(AskAction.OnInputChange("   "))
        viewModel.onAction(AskAction.OnSend)
        assertThat(chats.asked).isEmpty()
    }

    @Test
    fun `a failure the server never saw shows the question with Try again`() = runTest {
        val viewModel = createViewModel()
        viewModel.state.test {
            viewModel.onAction(AskAction.OnSuggestionClick("What is spacing?"))
            chats.streams.single().apply {
                send(ChatStreamEvent.Failed(retryable = true))
                close()
            }
            val items = expectMostRecentItem().items
            assertThat(items.map { it::class }).containsExactly(ChatItemUi.Question::class, ChatItemUi.Failed::class)
            assertThat((items[1] as ChatItemUi.Failed).question).isEqualTo("What is spacing?")

            viewModel.onAction(AskAction.OnRetry("What is spacing?"))
            assertThat(chats.asked.size).isEqualTo(2)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a stream that ends without a result counts as failed`() = runTest {
        val viewModel = createViewModel()
        viewModel.state.test {
            viewModel.onAction(AskAction.OnSuggestionClick("Q"))
            chats.streams.single().close()
            assertThat(expectMostRecentItem().items.last()).isInstanceOf<ChatItemUi.Failed>()
        }
    }

    @Test
    fun `a failure the server saved is shown once, from the thread`() = runTest {
        val viewModel = createViewModel()
        viewModel.state.test {
            viewModel.onAction(AskAction.OnSuggestionClick("Q"))
            chats.streams.single().apply {
                send(ChatStreamEvent.Failed(retryable = true))
                close()
            }
            chats.setThread(
                ChatScope.Everything,
                listOf(message("u", ChatRole.USER, "Q"), message("f", ChatRole.ASSISTANT, "", ChatMessageStatus.FAILED)),
            )
            assertThat(expectMostRecentItem().items.map { it.key }).containsExactly("u", "f")
        }
    }

    @Test
    fun `changing scope mid-answer drops it and loads the other thread`() = runTest {
        val viewModel = createViewModel()
        viewModel.state.test {
            viewModel.onAction(AskAction.OnSuggestionClick("Q"))
            viewModel.onAction(AskAction.OnScopeClick)
            assertThat(expectMostRecentItem().isScopeSheetVisible).isTrue()

            viewModel.onAction(AskAction.OnScopeApply(ChatScope.Document("d1")))
            val state = expectMostRecentItem()
            assertThat(state.scope).isEqualTo(ChatScope.Document("d1"))
            assertThat(state.documentTitle).isEqualTo("Doc d1")
            assertThat(state.isAnswering).isFalse()
            assertThat(state.isScopeSheetVisible).isFalse()
        }
        assertThat(chats.refreshed).containsExactly(ChatScope.Everything, ChatScope.Document("d1"))
    }

    @Test
    fun `scope and input survive process death`() = runTest {
        val savedState = SavedStateHandle()
        val viewModel = createViewModel(savedState)
        viewModel.onAction(AskAction.OnScopeApply(ChatScope.Document("d22")))
        viewModel.onAction(AskAction.OnInputChange("half a quest"))

        val restored = createViewModel(SavedStateHandle(savedState.keys().associateWith { savedState.get<Any>(it) }))
        restored.state.test {
            val state = expectMostRecentItem()
            assertThat(state.scope).isEqualTo(ChatScope.Document("d22"))
            assertThat(state.input).isEqualTo("half a quest")
        }
    }

    @Test
    fun `a collection route scopes to it, lists collections and asks there with its own suggestions`() = runTest {
        collections.collections.value = listOf(
            Collection("c1", "Subject A", listOf("d22"), 0, 1),
            Collection("c2", "Empty", emptyList(), 0, 2),
        )
        val viewModel = createViewModel(SavedStateHandle(mapOf(ARG_COLLECTION_ID to "c1")))
        viewModel.state.test {
            val state = expectMostRecentItem()
            assertThat(state.scope).isEqualTo(ChatScope.Collection("c1"))
            assertThat(state.collectionName).isEqualTo("Subject A")
            assertThat(state.scopeName).isEqualTo("Subject A")
            val options = state.scopeOptions.filter { it.scope is ChatScope.Collection }
            assertThat(options.map { it.title to it.isEnabled }).containsExactly("Empty" to false, "Subject A" to true)
            assertThat(options.last().readyCount).isEqualTo(1)
            // Suggestions come from the collection's own document only.
            assertThat(state.suggestions).containsExactly(
                QuestionSuggestion.Summarize("Doc d22"),
                QuestionSuggestion.KeyPointsOf("Doc d22"),
            )
        }
        viewModel.onAction(AskAction.OnInputChange("What is in it?"))
        viewModel.onAction(AskAction.OnSend)
        assertThat(chats.asked).containsExactly(ChatScope.Collection("c1") to "What is in it?")
        assertThat(ChatScope.Collection("c1") in chats.refreshed).isTrue()
        assertThat(collections.refreshCalls).isEqualTo(1)
    }

    @Test
    fun `a collection scope picked in the sheet survives process death`() = runTest {
        collections.collections.value = listOf(Collection("c1", "Subject A", listOf("d1"), 0, 1))
        val savedState = SavedStateHandle()
        createViewModel(savedState).onAction(AskAction.OnScopeApply(ChatScope.Collection("c1")))

        val restored = createViewModel(SavedStateHandle(savedState.keys().associateWith { savedState.get<Any>(it) }))
        restored.state.test {
            assertThat(expectMostRecentItem().scope).isEqualTo(ChatScope.Collection("c1"))
        }
    }

    @Test
    fun `a document chat is locked to its document and asks its initial question once`() = runTest {
        val savedState = SavedStateHandle(mapOf(ARG_DOCUMENT_ID to "d1", ARG_QUESTION to "What is it?"))
        val viewModel = createViewModel(savedState)
        viewModel.onAction(AskAction.OnScopeClick)
        viewModel.state.test {
            val state = expectMostRecentItem()
            assertThat(state.isScopeLocked).isTrue()
            assertThat(state.isScopeSheetVisible).isFalse()
        }
        assertThat(chats.asked).containsExactly(ChatScope.Document("d1") to "What is it?")

        createViewModel(SavedStateHandle(savedState.keys().associateWith { savedState.get<Any>(it) }))
        assertThat(chats.asked.size).isEqualTo(1)
    }

    @Test
    fun `search everything lands in the Everything thread with the question`() = runTest {
        val savedState = SavedStateHandle(mapOf(ARG_QUESTION to "Tax rate?", "ask_scope" to "d1"))
        createViewModel(savedState)
        assertThat(chats.asked).containsExactly(ChatScope.Everything to "Tax rate?")
    }

    @Test
    fun `new chat asks first and reports a failure`() = runTest {
        chats.newChatResult = Result.Error(DataError.Network.NO_INTERNET)
        val viewModel = createViewModel()
        viewModel.state.test {
            viewModel.onAction(AskAction.OnNewChatClick)
            assertThat(expectMostRecentItem().isNewChatDialogVisible).isTrue()
            cancelAndIgnoreRemainingEvents()
        }
        viewModel.events.test {
            viewModel.onAction(AskAction.OnNewChatConfirm)
            assertThat(awaitItem()).isEqualTo(
                AskEvent.ShowMessage(UiText.StringResource(DesignSystemR.string.error_no_internet)),
            )
        }
        assertThat(chats.newChats).containsExactly(ChatScope.Everything)
    }
}
