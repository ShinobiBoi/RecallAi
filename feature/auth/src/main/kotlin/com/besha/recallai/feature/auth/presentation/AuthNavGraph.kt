package com.besha.recallai.feature.auth.presentation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import com.besha.recallai.feature.auth.presentation.signin.SignInRoot
import com.besha.recallai.feature.auth.presentation.signup.SignUpRoot
import kotlinx.serialization.Serializable

/** The auth graph as a whole. It opens on Sign in. */
@Serializable data object AuthRoute

@Serializable data object SignInRoute

@Serializable data object SignUpRoute

/**
 * Sign in and Sign up. Leaving the graph needs no callback: a successful sign-in flips the
 * app-wide session flow, and :app swaps the whole signed-out surface for the signed-in one.
 */
fun NavGraphBuilder.authGraph(navController: NavController) {
    navigation<AuthRoute>(startDestination = SignInRoute) {
        composable<SignInRoute> {
            SignInRoot(
                onNavigateToSignUp = { navController.navigate(SignUpRoute) { launchSingleTop = true } },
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
}
