package com.besha.recallai.feature.search.presentation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlinx.serialization.Serializable

/** The Search tab. A [collectionId] opens it scoped to that collection (M7, "Search" on a collection). */
@Serializable
data class SearchRoute(val collectionId: String? = null)

/** Must match the property name above: type-safe navigation keys arguments by it. */
internal const val ARG_COLLECTION_ID = "collectionId"

/** A tapped result: the viewer opens [page] of the document with [quote] (the snippet) highlighted. */
data class SearchResultTarget(val documentId: String, val page: Int, val quote: String)

/** [onResultClick] opens the viewer (another feature), wired in :app. */
fun NavGraphBuilder.searchGraph(onResultClick: (SearchResultTarget) -> Unit) {
    composable<SearchRoute> {
        SearchRoot(onResultClick = onResultClick)
    }
}
