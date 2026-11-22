package com.besha.recallai.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.besha.recallai.ui.feature.auth.signin.SignInRoot
import com.besha.recallai.ui.feature.auth.signup.SignUpRoot
import com.besha.recallai.ui.feature.onboarding.OnboardingRoot

/**
 * Shown while signed out. Starts at onboarding on first launch, else at Sign in.
 * Signing in swaps the whole tree for [MainScaffold], so no back stack leaks across.
 */
@Composable
fun AuthNavHost(showOnboarding: Boolean, modifier: Modifier = Modifier) {
    val navController = rememberNavController()
    NavHost(
        navController = navController,
        startDestination = if (showOnboarding) OnboardingRoute else SignInRoute,
        modifier = modifier,
    ) {
        authGraph(navController)
    }
}

private fun NavGraphBuilder.authGraph(navController: NavHostController) {
    composable<OnboardingRoute> {
        OnboardingRoot(
            onNavigateToSignIn = {
                navController.navigate(SignInRoute) {
                    popUpTo<OnboardingRoute> { inclusive = true }
                }
            },
            onNavigateToSignUp = {
                // Sign in sits under Sign up, so Back from Sign up lands on Sign in.
                navController.navigate(SignInRoute) {
                    popUpTo<OnboardingRoute> { inclusive = true }
                }
                navController.navigate(SignUpRoute)
            },
        )
    }
    composable<SignInRoute> {
        SignInRoot(
            onNavigateToSignUp = {
                navController.navigate(SignUpRoute) { launchSingleTop = true }
            },
        )
    }
    composable<SignUpRoute> {
        SignUpRoot(
            onNavigateBack = { navController.navigateUp() },
            onNavigateToSignIn = {
                if (!navController.popBackStack(SignInRoute, inclusive = false)) {
                    navController.navigate(SignInRoute)
                }
            },
        )
    }
}
