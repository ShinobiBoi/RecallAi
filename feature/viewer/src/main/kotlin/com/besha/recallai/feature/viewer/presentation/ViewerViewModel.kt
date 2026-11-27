package com.besha.recallai.feature.viewer.presentation

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.besha.recallai.core.designsystem.util.UiText
import com.besha.recallai.core.designsystem.util.toUiText
import com.besha.recallai.core.domain.util.DataError
import com.besha.recallai.core.domain.util.onFailure
import com.besha.recallai.core.domain.util.onSuccess
import com.besha.recallai.feature.viewer.R
import com.besha.recallai.feature.viewer.domain.usecase.FindPassageUseCase
import com.besha.recallai.feature.viewer.domain.usecase.GetPdfFileUseCase
import com.besha.recallai.feature.viewer.domain.usecase.ObserveViewerDocumentUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * The PDF viewer (M6): gets a local copy (downloading it if needed), keeps the current page (survives
 * process death), and finds the cited passage on the cited page for the highlight. Rendering is the
 * screen's job (platform PdfRenderer).
 */
@HiltViewModel
internal class ViewerViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    observeDocument: ObserveViewerDocumentUseCase,
    private val getPdfFile: GetPdfFileUseCase,
    private val findPassage: FindPassageUseCase,
) : ViewModel() {

    private val documentId: String = checkNotNull(savedStateHandle[ViewerArgs.DOCUMENT_ID]) {
        "ViewerRoute.documentId is missing"
    }
    private val citedPage: Int = savedStateHandle.get<Int>(ViewerArgs.PAGE)?.coerceAtLeast(1) ?: 1
    private val quote: String? = savedStateHandle.get<String>(ViewerArgs.QUOTE)?.takeIf { it.isNotBlank() }

    private val ui = MutableStateFlow(
        ViewerState(
            documentId = documentId,
            currentPage = savedStateHandle.get<Int>(KEY_PAGE) ?: citedPage,
            citedPage = citedPage,
            quote = quote,
            citationNumber = savedStateHandle.get<Int>(ViewerArgs.CITATION_NUMBER) ?: 0,
            question = savedStateHandle.get<String>(ViewerArgs.QUESTION)?.takeIf { it.isNotBlank() },
        ),
    )

    // onStart: the page opens without waiting for the cached row (title and page count fill in when it comes).
    val state: StateFlow<ViewerState> = combine(ui, observeDocument(documentId).onStart { emit(null) }) { ui, document ->
        ui.copy(
            title = document?.title ?: ui.title,
            pageCount = ui.pageCount ?: document?.pageCount,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ui.value)

    init {
        loadFile()
    }

    fun onAction(action: ViewerAction) {
        when (action) {
            ViewerAction.OnNextPage -> goTo(ui.value.currentPage + 1)
            ViewerAction.OnPreviousPage -> goTo(ui.value.currentPage - 1)
            ViewerAction.OnGoToCitedPage -> goTo(citedPage)
            ViewerAction.OnRetry -> loadFile()
            is ViewerAction.OnFileOpened -> ui.update { state ->
                val count = action.pageCount.coerceAtLeast(1)
                state.copy(pageCount = count, currentPage = state.currentPage.coerceIn(1, count))
            }
            ViewerAction.OnFileUnreadable -> ui.update {
                it.copy(file = ViewerFile.Error(UiText.StringResource(R.string.viewer_error_unreadable), canRetry = false))
            }
        }
    }

    private fun goTo(page: Int) {
        val count = ui.value.pageCount ?: state.value.pageCount ?: return
        val target = page.coerceIn(1, count)
        savedStateHandle[KEY_PAGE] = target
        ui.update { it.copy(currentPage = target) }
    }

    private fun loadFile() {
        if (ui.value.file is ViewerFile.Ready) return
        ui.update { it.copy(file = ViewerFile.Loading) }
        viewModelScope.launch {
            getPdfFile(documentId)
                .onSuccess { path ->
                    ui.update { it.copy(file = ViewerFile.Ready(path)) }
                    if (quote != null) {
                        val rects = findPassage(path, citedPage, quote)
                        ui.update { it.copy(highlights = rects) }
                    }
                }
                .onFailure { error ->
                    val message = if (error == DataError.Local.NOT_FOUND) {
                        UiText.StringResource(R.string.viewer_error_deleted)
                    } else {
                        error.toUiText()
                    }
                    ui.update {
                        it.copy(file = ViewerFile.Error(message, canRetry = error != DataError.Local.NOT_FOUND))
                    }
                }
        }
    }

    private companion object {
        const val KEY_PAGE = "viewer_page"
    }
}
