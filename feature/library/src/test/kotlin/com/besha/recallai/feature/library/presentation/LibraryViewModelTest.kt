package com.besha.recallai.feature.library.presentation

import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.hasSize
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNull
import assertk.assertions.isTrue
import com.besha.recallai.core.designsystem.util.UiText
import com.besha.recallai.core.domain.usecase.ObserveAuthStateUseCase
import com.besha.recallai.core.domain.util.DataError
import com.besha.recallai.core.domain.util.PdfImportError
import com.besha.recallai.core.domain.util.Result
import com.besha.recallai.core.model.AuthState
import com.besha.recallai.core.model.Document
import com.besha.recallai.core.model.DocumentStatus
import com.besha.recallai.core.model.User
import com.besha.recallai.core.testing.FakeAuthRepository
import com.besha.recallai.core.testing.FakeDocumentRepository
import com.besha.recallai.core.testing.MainDispatcherExtension
import com.besha.recallai.feature.library.R
import com.besha.recallai.feature.library.domain.RelativeTime
import com.besha.recallai.feature.library.domain.TimeOfDay
import com.besha.recallai.feature.library.domain.usecase.GetRelativeTimeUseCase
import com.besha.recallai.feature.library.domain.usecase.GetTimeOfDayUseCase
import com.besha.recallai.feature.library.domain.usecase.ObserveDocumentsUseCase
import com.besha.recallai.feature.library.domain.usecase.RefreshDocumentsUseCase
import com.besha.recallai.feature.library.domain.usecase.UploadPdfUseCase
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import com.besha.recallai.core.designsystem.R as DesignSystemR

/*
 * Break vectors: the cache emitting before / after the first refresh (skeleton must not flash to
 * "empty"), a failed refresh with and without cached rows, a double pick or double pull while busy,
 * every import error reaching the user, names that are blank, emoji-led or multi-word.
 */
class LibraryViewModelTest {

    @JvmField
    @RegisterExtension
    val mainDispatcher = MainDispatcherExtension()

    private val now = Instant.parse("2026-11-24T09:00:00Z")
    private val clock = Clock.fixed(now, ZoneOffset.UTC)

    private val auth = FakeAuthRepository().apply {
        authState.value = AuthState.SignedIn(User(id = "u1", email = "amira@example.com", name = "Amira Haddad"))
    }
    private val documents = FakeDocumentRepository()

    private fun createViewModel() = LibraryViewModel(
        observeAuthState = ObserveAuthStateUseCase(auth),
        observeDocuments = ObserveDocumentsUseCase(documents),
        refreshDocuments = RefreshDocumentsUseCase(documents),
        uploadPdf = UploadPdfUseCase(documents),
        getRelativeTime = GetRelativeTimeUseCase(clock),
        getTimeOfDay = GetTimeOfDayUseCase(clock),
    )

    private fun document(id: String, status: DocumentStatus = DocumentStatus.READY, progress: Int = 0) = Document(
        id = id,
        title = "Doc $id",
        fileName = "$id.pdf",
        sizeBytes = 1_000,
        pageCount = 12,
        status = status,
        progress = progress,
        createdAtMillis = now.toEpochMilli(),
    )

    @Test
    fun `stays loading until the first refresh finishes, then shows empty`() = runTest {
        documents.refreshGate = CompletableDeferred()
        val viewModel = createViewModel()

        viewModel.state.test {
            documents.emitDocuments(emptyList())
            val loading = expectMostRecentItem()
            assertThat(loading.isLoading).isTrue()
            assertThat(loading.isEmpty).isFalse()

            documents.refreshGate!!.complete(Unit)
            val loaded = awaitItem()
            assertThat(loaded.isLoading).isFalse()
            assertThat(loaded.isEmpty).isTrue()
        }
    }

    @Test
    fun `cached rows show right away, mapped for the UI`() = runTest {
        documents.refreshGate = CompletableDeferred()
        val viewModel = createViewModel()

        viewModel.state.test {
            documents.emitDocuments(
                listOf(document("1", DocumentStatus.UPLOADING, progress = 40), document("2", DocumentStatus.READY)),
            )
            val state = expectMostRecentItem()
            assertThat(state.isLoading).isFalse()
            assertThat(state.documents).containsExactly(
                DocumentUi("1", "Doc 1", 12, RelativeTime.JustNow, DocumentStatus.UPLOADING, 0.4f),
                DocumentUi("2", "Doc 2", 12, RelativeTime.JustNow, DocumentStatus.READY, null),
            )
        }
    }

    @Test
    fun `failed refresh keeps the cached rows and shows a message`() = runTest {
        documents.refreshResult = Result.Error(DataError.Network.NO_INTERNET)
        documents.emitDocuments(listOf(document("1")))
        val viewModel = createViewModel()

        viewModel.events.test {
            assertThat(awaitItem()).isEqualTo(
                LibraryEvent.ShowMessage(UiText.StringResource(DesignSystemR.string.error_no_internet)),
            )
        }
        viewModel.state.test {
            val state = expectMostRecentItem()
            assertThat(state.documents).hasSize(1)
            assertThat(state.isRefreshing).isFalse()
        }
    }

    @Test
    fun `failed first refresh with an empty cache ends in the empty state`() = runTest {
        documents.refreshResult = Result.Error(DataError.Network.REQUEST_TIMEOUT)
        documents.emitDocuments(emptyList())
        val viewModel = createViewModel()

        viewModel.state.test {
            assertThat(expectMostRecentItem().isEmpty).isTrue()
        }
    }

    @Test
    fun `pull to refresh shows the indicator and ignores a second pull while running`() = runTest {
        documents.emitDocuments(listOf(document("1")))
        val viewModel = createViewModel() // initial refresh completes immediately
        documents.refreshGate = CompletableDeferred()

        viewModel.state.test {
            viewModel.onAction(LibraryAction.OnRefresh)
            viewModel.onAction(LibraryAction.OnRefresh)
            assertThat(expectMostRecentItem().isRefreshing).isTrue()
            assertThat(documents.refreshCalls).isEqualTo(2) // init + one pull

            documents.refreshGate!!.complete(Unit)
            assertThat(awaitItem().isRefreshing).isFalse()
        }
    }

    @Test
    fun `picking a PDF closes the sheet and ignores a second pick while importing`() = runTest {
        documents.stageGate = CompletableDeferred()
        val viewModel = createViewModel()

        viewModel.state.test {
            viewModel.onAction(LibraryAction.OnAddClick)
            assertThat(expectMostRecentItem().isAddSheetOpen).isTrue()

            viewModel.onAction(LibraryAction.OnPdfPicked("content://a"))
            viewModel.onAction(LibraryAction.OnPdfPicked("content://b"))
            val importing = expectMostRecentItem()
            assertThat(importing.isImporting).isTrue()
            assertThat(importing.isAddSheetOpen).isFalse()
            assertThat(documents.stageCalls.map { it.first }).containsExactly("content://a")

            documents.stageGate!!.complete(Unit)
            assertThat(awaitItem().isImporting).isFalse()
        }
        assertThat(documents.startedUploads).hasSize(1)
    }

    @ParameterizedTest
    @CsvSource(
        "NOT_A_PDF, import_error_not_pdf",
        "UNREADABLE, import_error_unreadable",
        "NO_PAGES, import_error_no_pages",
    )
    fun `import errors become messages`(error: PdfImportError, stringName: String) = runTest {
        documents.stageResult = Result.Error(error)
        val viewModel = createViewModel()
        val expectedId = R.string::class.java.getField(stringName).getInt(null)

        viewModel.events.test {
            viewModel.onAction(LibraryAction.OnPdfPicked("content://x"))
            assertThat(awaitItem()).isEqualTo(LibraryEvent.ShowMessage(UiText.StringResource(expectedId)))
        }
    }

    @Test
    fun `limit errors carry the limit in the message`() = runTest {
        documents.stageResult = Result.Error(PdfImportError.TOO_MANY_PAGES)
        val viewModel = createViewModel()

        viewModel.events.test {
            viewModel.onAction(LibraryAction.OnPdfPicked("content://x"))
            assertThat(awaitItem()).isEqualTo(
                LibraryEvent.ShowMessage(UiText.StringResource(R.string.import_error_too_many_pages, arrayOf(300))),
            )
        }
    }

    @Test
    fun `greeting uses the first name and the morning at 9 UTC`() = runTest {
        val viewModel = createViewModel()
        viewModel.state.test {
            val state = expectMostRecentItem()
            assertThat(state.timeOfDay).isEqualTo(TimeOfDay.MORNING)
            assertThat(state.firstName).isEqualTo("Amira")
            assertThat(state.avatarInitial).isEqualTo("A")
        }
    }

    @ParameterizedTest(name = "name \"{0}\" -> first \"{1}\", initial \"{2}\"")
    @CsvSource(
        "'   ', , Z",
        "'😀 Amira', 😀, 😀",
        "'  léa   Martin ', léa, L",
    )
    fun `blank, emoji and padded names`(name: String, firstName: String?, initial: String) = runTest {
        auth.authState.value = AuthState.SignedIn(User(id = "u1", email = "zed@example.com", name = name))
        val viewModel = createViewModel()
        viewModel.state.test {
            val state = expectMostRecentItem()
            assertThat(state.firstName).isEqualTo(firstName)
            assertThat(state.avatarInitial).isEqualTo(initial)
        }
    }

    @Test
    fun `signed out shows no name`() = runTest {
        auth.authState.value = AuthState.SignedOut
        val viewModel = createViewModel()
        viewModel.state.test {
            val state = expectMostRecentItem()
            assertThat(state.firstName).isNull()
            assertThat(state.avatarInitial).isEqualTo("")
        }
    }
}
