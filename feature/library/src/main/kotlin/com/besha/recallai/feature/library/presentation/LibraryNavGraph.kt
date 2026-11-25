package com.besha.recallai.feature.library.presentation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlinx.serialization.Serializable

@Serializable data object LibraryRoute

/** The Library tab. Search and Profile are other tabs, so :app wires these callbacks to tab switches. */
fun NavGraphBuilder.libraryGraph(
    onSearchClick: () -> Unit,
    onProfileClick: () -> Unit,
) {
    composable<LibraryRoute> {
        LibraryRoot(onSearchClick = onSearchClick, onProfileClick = onProfileClick)
    }
}
