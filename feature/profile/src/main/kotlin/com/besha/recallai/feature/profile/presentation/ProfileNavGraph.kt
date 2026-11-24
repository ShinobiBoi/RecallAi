package com.besha.recallai.feature.profile.presentation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlinx.serialization.Serializable

@Serializable data object ProfileRoute

/** The Profile tab. Signing out needs no callback: the session flow swaps the app's surface. */
fun NavGraphBuilder.profileGraph() {
    composable<ProfileRoute> { ProfileRoot() }
}
