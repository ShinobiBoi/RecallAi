package com.besha.recallai.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import com.besha.recallai.feature.auth.presentation.AuthRoute
import com.besha.recallai.feature.auth.presentation.SignUpRoute
import com.besha.recallai.feature.auth.presentation.authGraph
import com.besha.recallai.feature.onboarding.presentation.OnboardingRoute
import com.besha.recallai.feature.onboarding.presentation.onboardingGraph

/**
 * Shown while signed out. Starts at onboarding on first launch, else at the auth graph (Sign in).
 * Signing in swaps the whole tree for [MainScaffold], so no back stack leaks across.
 *
 * Onboarding and auth are separate features that never import each other: the jumps from
 * onboarding into auth are wired here.
 */
@Composable
fun SignedOutNavHost(showOnboarding: Boolean, modifier: Modifier = Modifier) {
    val navController = rememberNavController()
    NavHost(
        navController = navController,
        startDestination = if (showOnboarding) OnboardingRoute else AuthRoute,
        modifier = modifier,
    ) {
        onboardingGraph(
            onNavigateToSignIn = {
                navController.navigate(AuthRoute) {
                    popUpTo<OnboardingRoute> { inclusive = true }
                }
            },
            onNavigateToSignUp = {
                // Sign in sits under Sign up, so Back from Sign up lands on Sign in.
                navController.navigate(AuthRoute) {
                    popUpTo<OnboardingRoute> { inclusive = true }
                }
                navController.navigate(SignUpRoute)
            },
        )
        authGraph(navController)
    }
}
