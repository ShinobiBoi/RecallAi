package com.besha.recallai.feature.viewer.presentation

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import com.besha.recallai.core.designsystem.util.UiText
import com.besha.recallai.core.domain.util.DataError
import com.besha.recallai.core.domain.util.Result
import com.besha.recallai.core.model.PageRect
import com.besha.recallai.core.testing.FakeDocumentRepository
import com.besha.recallai.core.testing.FakePdfRepository
import com.besha.recallai.core.testing.MainDispatcherExtension
import com.besha.recallai.feature.viewer.R
import com.besha.recallai.feature.viewer.domain.usecase.FindPassageUseCase
import com.besha.recallai.feature.viewer.domain.usecase.GetPdfFileUseCase
import com.besha.recallai.feature.viewer.domain.usecase.ObserveViewerDocumentUseCase
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

/*
 * Break vectors: paging past the first/last page, a cited page beyond the page count, a download failure
 * and retry, a deleted document (no retry), no quote (no passage lookup), process death on another page.
 */
class ViewerViewModelTest {

    @JvmField
    @RegisterExtension
    val mainDispatcher = MainDispatcherExtension()

    private val pdfs = FakePdfRepository()
    private val documents = FakeDocumentRepository()

    private fun createViewModel(
        page: Int = 3,
        quote: String? = "spaced reviews work",
        savedState: SavedStateHandle = SavedStateHandle(
            mapOf(ViewerArgs.DOCUMENT_ID to "d1", ViewerArgs.PAGE to page, ViewerArgs.QUOTE to quote, ViewerArgs.CITATION_NUMBER to 2),
        ),
    ) = ViewerViewModel(
        savedStateHandle = savedState,
        observeDocument = ObserveViewerDocumentUseCase(documents),
        getPdfFile = GetPdfFileUseCase(pdfs),
        findPassage = FindPassageUseCase(pdfs),
    )

    @Test
    fun `opens the cited page with the passage highlighted`() = runTest {
        pdfs.passageRects = listOf(PageRect(0.1f, 0.2f, 0.9f, 0.25f))
        val viewModel = createViewModel()
        viewModel.state.test {
            val state = expectMostRecentItem()
            assertThat(state.file).isEqualTo(ViewerFile.Ready("/cache/doc.pdf"))
            assertThat(state.currentPage).isEqualTo(3)
            assertThat(state.highlights).containsExactly(PageRect(0.1f, 0.2f, 0.9f, 0.25f))
            assertThat(state.citationNumber).isEqualTo(2)
        }
        assertThat(pdfs.passageRequests).containsExactly(Triple("/cache/doc.pdf", 3, "spaced reviews work"))
    }

    @Test
    fun `paging stays inside the document and can return to the cited page`() = runTest {
        val viewModel = createViewModel(page = 2)
        viewModel.state.test {
            viewModel.onAction(ViewerAction.OnFileOpened(pageCount = 3))
            viewModel.onAction(ViewerAction.OnNextPage)
            viewModel.onAction(ViewerAction.OnNextPage)
            val last = expectMostRecentItem()
            assertThat(last.currentPage).isEqualTo(3)
            assertThat(last.canGoForward).isFalse()
            assertThat(last.isOnCitedPage).isFalse()

            viewModel.onAction(ViewerAction.OnGoToCitedPage)
            viewModel.onAction(ViewerAction.OnPreviousPage)
            viewModel.onAction(ViewerAction.OnPreviousPage)
            val first = expectMostRecentItem()
            assertThat(first.currentPage).isEqualTo(1)
            assertThat(first.canGoBack).isFalse()
        }
    }

    @Test
    fun `a cited page past the end is clamped once the page count is known`() = runTest {
        val viewModel = createViewModel(page = 40)
        viewModel.state.test {
            viewModel.onAction(ViewerAction.OnFileOpened(pageCount = 21))
            assertThat(expectMostRecentItem().currentPage).isEqualTo(21)
        }
    }

    @Test
    fun `a failed download can be retried`() = runTest {
        pdfs.fileResult = Result.Error(DataError.Network.NO_INTERNET)
        val viewModel = createViewModel()
        viewModel.state.test {
            val failed = expectMostRecentItem().file as ViewerFile.Error
            assertThat(failed.canRetry).isTrue()

            pdfs.fileResult = Result.Success("/files/d1.pdf")
            viewModel.onAction(ViewerAction.OnRetry)
            assertThat(expectMostRecentItem().file).isEqualTo(ViewerFile.Ready("/files/d1.pdf"))
        }
        assertThat(pdfs.fileRequests.size).isEqualTo(2)
    }

    @Test
    fun `a deleted document says so and offers no retry`() = runTest {
        pdfs.fileResult = Result.Error(DataError.Local.NOT_FOUND)
        val viewModel = createViewModel()
        viewModel.state.test {
            assertThat(expectMostRecentItem().file).isEqualTo(
                ViewerFile.Error(UiText.StringResource(R.string.viewer_error_deleted), canRetry = false),
            )
        }
    }

    @Test
    fun `a plain page (no quote) looks nothing up`() = runTest {
        val viewModel = createViewModel(quote = null)
        viewModel.state.test {
            assertThat(expectMostRecentItem().highlights).isEmpty()
        }
        assertThat(pdfs.passageRequests).isEmpty()
    }

    @Test
    fun `the page survives process death`() = runTest {
        val savedState = SavedStateHandle(mapOf(ViewerArgs.DOCUMENT_ID to "d1", ViewerArgs.PAGE to 1))
        val viewModel = createViewModel(savedState = savedState)
        viewModel.onAction(ViewerAction.OnFileOpened(pageCount = 5))
        viewModel.onAction(ViewerAction.OnNextPage)

        val restored = createViewModel(savedState = SavedStateHandle(savedState.keys().associateWith { savedState.get<Any>(it) }))
        restored.state.test {
            assertThat(expectMostRecentItem().currentPage).isEqualTo(2)
        }
    }
}
