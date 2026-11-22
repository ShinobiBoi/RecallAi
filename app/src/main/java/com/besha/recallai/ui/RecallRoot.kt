package com.besha.recallai.ui

import androidx.compose.animation.Crossfade
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.besha.recallai.ui.feature.splash.SplashScreen
import com.besha.recallai.ui.navigation.AuthNavHost
import com.besha.recallai.ui.navigation.MainScaffold

private enum class RootSurface { Splash, SignedOut, SignedIn }

/**
 * Picks the top-level surface. Each surface owns its own NavController, so switching resets the back stack.
 * Crossfade is keyed by surface only: when onboarding finishes the flag flips, but the signed-out
 * NavHost must stay put (it is already navigating to Sign in / Sign up).
 */
@Composable
fun RecallRoot(rootState: RootState) {
    val surface = when (rootState) {
        RootState.Splash -> RootSurface.Splash
        is RootState.SignedOut -> RootSurface.SignedOut
        RootState.SignedIn -> RootSurface.SignedIn
    }
    Crossfade(targetState = surface, label = "root") { target ->
        when (target) {
            RootSurface.Splash -> SplashScreen()
            RootSurface.SignedOut -> {
                // Read once when this surface appears; later changes must not rebuild the graph.
                val showOnboarding = remember { (rootState as? RootState.SignedOut)?.showOnboarding ?: false }
                AuthNavHost(showOnboarding = showOnboarding)
            }
            RootSurface.SignedIn -> MainScaffold()
        }
    }
}
