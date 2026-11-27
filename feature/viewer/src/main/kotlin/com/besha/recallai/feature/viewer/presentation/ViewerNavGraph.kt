package com.besha.recallai.feature.viewer.presentation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlinx.serialization.Serializable

/**
 * The PDF opened at [page] (1-based). [quote] is highlighted on that page and shown in the bottom card
 * (a chat citation or a search result); null for a plain page (a summary key point).
 * [citationNumber] is the source number in the answer (0 = not from an answer); [question] is the
 * question the answer was for.
 */
@Serializable
data class ViewerRoute(
    val documentId: String,
    val page: Int,
    val quote: String? = null,
    val citationNumber: Int = 0,
    val question: String? = null,
)

/** Must match the property names above: type-safe navigation keys arguments by them. */
internal object ViewerArgs {
    const val DOCUMENT_ID = "documentId"
    const val PAGE = "page"
    const val QUOTE = "quote"
    const val CITATION_NUMBER = "citationNumber"
    const val QUESTION = "question"
}

/** [onOpenDetails] opens the document's Detail screen (another feature), wired in :app. */
fun NavGraphBuilder.viewerGraph(
    onBack: () -> Unit,
    onOpenDetails: (documentId: String) -> Unit,
) {
    composable<ViewerRoute> {
        ViewerRoot(onBack = onBack, onOpenDetails = onOpenDetails)
    }
}
