package com.besha.recallai.feature.library.presentation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlinx.serialization.Serializable

@Serializable data object LibraryRoute

/**
 * The Library tab. Search and Profile are other tabs, so :app wires those callbacks to tab switches;
 * [onDocumentClick] opens the Detail screen and the collection callbacks open the Collections feature (M7),
 * all wired in :app.
 */
fun NavGraphBuilder.libraryGraph(
    onSearchClick: () -> Unit,
    onProfileClick: () -> Unit,
    onDocumentClick: (documentId: String) -> Unit,
    onCollectionsClick: () -> Unit,
    onCollectionClick: (collectionId: String) -> Unit,
    onNewCollectionClick: () -> Unit,
) {
    composable<LibraryRoute> {
        LibraryRoot(
            onSearchClick = onSearchClick,
            onProfileClick = onProfileClick,
            onDocumentClick = onDocumentClick,
            onCollectionsClick = onCollectionsClick,
            onCollectionClick = onCollectionClick,
            onNewCollectionClick = onNewCollectionClick,
        )
    }
}
