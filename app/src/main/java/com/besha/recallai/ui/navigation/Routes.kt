package com.besha.recallai.ui.navigation

import kotlinx.serialization.Serializable

// Signed-out graph
@Serializable data object OnboardingRoute
@Serializable data object SignInRoute
@Serializable data object SignUpRoute

// Main graph (bottom navigation tabs)
@Serializable data object LibraryRoute
@Serializable data object SearchRoute
@Serializable data object AskRoute
@Serializable data object ProfileRoute
