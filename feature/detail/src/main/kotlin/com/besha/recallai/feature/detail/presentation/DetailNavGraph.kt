package com.besha.recallai.feature.detail.presentation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import kotlinx.serialization.Serializable

/** One document's Detail screen. */
@Serializable
data class DetailRoute(val documentId: String) {
    internal companion object {
        /** Must match the property name above: type-safe navigation keys arguments by it. */
        const val ARG_DOCUMENT_ID = "documentId"
    }
}

/**
 * [onBack] leaves Detail (back arrow, "Keep browsing library", or the document disappearing).
 * [onOpenPage] opens the viewer at a key point's page; [onOpenChat] opens the document chat, asking
 * [question] right away when it isn't null. Both are other features, wired in :app.
 */
fun NavGraphBuilder.detailGraph(
    onBack: () -> Unit,
    onOpenPage: (documentId: String, page: Int) -> Unit,
    onOpenChat: (documentId: String, question: String?) -> Unit,
) {
    composable<DetailRoute> { entry ->
        val documentId = entry.toRoute<DetailRoute>().documentId
        DetailRoot(
            onBack = onBack,
            onOpenPage = { page -> onOpenPage(documentId, page) },
            onOpenChat = { question -> onOpenChat(documentId, question) },
        )
    }
}
