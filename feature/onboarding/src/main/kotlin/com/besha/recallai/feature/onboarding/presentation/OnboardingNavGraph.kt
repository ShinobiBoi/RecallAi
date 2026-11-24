package com.besha.recallai.feature.onboarding.presentation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlinx.serialization.Serializable

@Serializable data object OnboardingRoute

/** First-run onboarding. Where "Skip" and "Get started" lead is decided by :app (they open the auth feature). */
fun NavGraphBuilder.onboardingGraph(
    onNavigateToSignIn: () -> Unit,
    onNavigateToSignUp: () -> Unit,
) {
    composable<OnboardingRoute> {
        OnboardingRoot(
            onNavigateToSignIn = onNavigateToSignIn,
            onNavigateToSignUp = onNavigateToSignUp,
        )
    }
}
