package com.besha.recallai.feature.search.presentation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlinx.serialization.Serializable

/** The Search tab. */
@Serializable data object SearchRoute

/** [onDocumentClick] opens a result's document (another feature), wired in :app. */
fun NavGraphBuilder.searchGraph(onDocumentClick: (documentId: String) -> Unit) {
    composable<SearchRoute> {
        SearchRoot(onDocumentClick = onDocumentClick)
    }
}
