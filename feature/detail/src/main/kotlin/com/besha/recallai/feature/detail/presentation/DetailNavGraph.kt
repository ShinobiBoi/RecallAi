package com.besha.recallai.feature.detail.presentation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlinx.serialization.Serializable

/** One document's Detail screen. */
@Serializable
data class DetailRoute(val documentId: String) {
    internal companion object {
        /** Must match the property name above: type-safe navigation keys arguments by it. */
        const val ARG_DOCUMENT_ID = "documentId"
    }
}

/** [onBack] leaves Detail (back arrow, "Keep browsing library", or the document disappearing). */
fun NavGraphBuilder.detailGraph(onBack: () -> Unit) {
    composable<DetailRoute> {
        DetailRoot(onBack = onBack)
    }
}
