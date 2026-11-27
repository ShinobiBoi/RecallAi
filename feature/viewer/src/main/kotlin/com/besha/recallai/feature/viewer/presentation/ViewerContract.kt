package com.besha.recallai.feature.viewer.presentation

import androidx.compose.runtime.Immutable
import com.besha.recallai.core.designsystem.util.UiText
import com.besha.recallai.core.model.PageRect

@Immutable
internal data class ViewerState(
    val documentId: String = "",
    val title: String = "",
    val file: ViewerFile = ViewerFile.Loading,
    /** 1-based. */
    val currentPage: Int = 1,
    /** Known once the renderer opened the file (or from the library). */
    val pageCount: Int? = null,
    val citedPage: Int = 1,
    val quote: String? = null,
    val citationNumber: Int = 0,
    val question: String? = null,
    /** Highlight on [citedPage]; empty while searching or when the passage wasn't found. */
    val highlights: List<PageRect> = emptyList(),
) {
    val canGoBack: Boolean get() = currentPage > 1
    val canGoForward: Boolean get() = pageCount?.let { currentPage < it } ?: false
    val isOnCitedPage: Boolean get() = currentPage == citedPage
}

internal sealed interface ViewerFile {
    data object Loading : ViewerFile
    data class Ready(val path: String) : ViewerFile
    data class Error(val message: UiText, val canRetry: Boolean) : ViewerFile
}

internal sealed interface ViewerAction {
    data object OnNextPage : ViewerAction
    data object OnPreviousPage : ViewerAction
    data object OnGoToCitedPage : ViewerAction
    data object OnRetry : ViewerAction

    /** The renderer opened the file and found [pageCount] pages. */
    data class OnFileOpened(val pageCount: Int) : ViewerAction

    /** The renderer couldn't open the file (damaged or not a PDF). */
    data object OnFileUnreadable : ViewerAction
}
