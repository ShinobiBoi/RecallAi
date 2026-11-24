package com.besha.recallai

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.besha.recallai.core.domain.usecase.ObserveAuthStateUseCase
import com.besha.recallai.core.domain.usecase.ObserveOnboardingCompletedUseCase
import com.besha.recallai.core.model.AuthState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** Which top-level surface the app shows. */
sealed interface RootState {
    /** Branded splash: shown for a minimum time and until session + onboarding flag are known. */
    data object Splash : RootState

    /** Signed out. [showOnboarding] is true on the very first launch. */
    data class SignedOut(val showOnboarding: Boolean) : RootState

    data object SignedIn : RootState
}

@HiltViewModel
class MainViewModel @Inject constructor(
    observeAuthState: ObserveAuthStateUseCase,
    observeOnboardingCompleted: ObserveOnboardingCompletedUseCase,
) : ViewModel() {

    private val minimumSplashElapsed = flow {
        emit(false)
        delay(MIN_SPLASH_MILLIS)
        emit(true)
    }

    val rootState: StateFlow<RootState> = combine(
        observeAuthState(),
        observeOnboardingCompleted(),
        minimumSplashElapsed,
    ) { auth, onboardingCompleted, splashElapsed ->
        when {
            !splashElapsed || auth is AuthState.Loading -> RootState.Splash
            auth is AuthState.SignedIn -> RootState.SignedIn
            else -> RootState.SignedOut(showOnboarding = !onboardingCompleted)
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, RootState.Splash)

    companion object {
        const val MIN_SPLASH_MILLIS = 1_200L
    }
}
