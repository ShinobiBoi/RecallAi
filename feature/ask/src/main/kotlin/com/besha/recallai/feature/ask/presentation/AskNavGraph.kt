package com.besha.recallai.feature.ask.presentation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlinx.serialization.Serializable

/**
 * The Ask tab. A [question] is asked right away in the Everything scope ("Search everything instead").
 * A [collectionId] opens the tab scoped to that collection (M7, "Ask" on a collection).
 */
@Serializable
data class AskRoute(val question: String? = null, val collectionId: String? = null)

/** Chat about one document, opened from its Detail screen. A [question] is asked right away. */
@Serializable
data class DocumentChatRoute(val documentId: String, val question: String? = null)

/** Must match the property names above: type-safe navigation keys arguments by them. */
internal const val ARG_DOCUMENT_ID = "documentId"
internal const val ARG_QUESTION = "question"
internal const val ARG_COLLECTION_ID = "collectionId"

/** What a tapped citation opens (the viewer, another feature); wired in :app. */
data class CitationTarget(
    val documentId: String,
    val page: Int,
    val quote: String,
    val documentTitle: String,
    val citationNumber: Int,
    val question: String?,
)

/**
 * [onOpenCitation] opens the viewer, [onSearchEverything] asks the question in the Ask tab's Everything scope,
 * [onAddDocument] goes to the Library, [onBack] leaves the document chat. All wired in :app.
 */
fun NavGraphBuilder.askGraph(
    onOpenCitation: (CitationTarget) -> Unit,
    onSearchEverything: (question: String) -> Unit,
    onAddDocument: () -> Unit,
    onBack: () -> Unit,
) {
    composable<AskRoute> {
        AskRoot(
            onOpenCitation = onOpenCitation,
            onSearchEverything = onSearchEverything,
            onAddDocument = onAddDocument,
            onBack = onBack,
        )
    }
    composable<DocumentChatRoute> {
        AskRoot(
            onOpenCitation = onOpenCitation,
            onSearchEverything = onSearchEverything,
            onAddDocument = onAddDocument,
            onBack = onBack,
        )
    }
}
