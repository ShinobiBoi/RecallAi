package com.besha.recallai.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.besha.recallai.domain.model.AuthState
import com.besha.recallai.domain.repository.AuthRepository
import com.besha.recallai.domain.repository.OnboardingRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

/** Which top-level surface the app shows. */
sealed interface RootState {
    /** Branded splash: shown for a minimum time and until session + onboarding flag are known. */
    data object Splash : RootState

    /** Signed out. [showOnboarding] is true on the very first launch. */
    data class SignedOut(val showOnboarding: Boolean) : RootState

    data object SignedIn : RootState
}

class MainViewModel(
    authRepository: AuthRepository,
    onboardingRepository: OnboardingRepository,
) : ViewModel() {

    private val minimumSplashElapsed = flow {
        emit(false)
        delay(MIN_SPLASH_MILLIS)
        emit(true)
    }

    val rootState: StateFlow<RootState> = combine(
        authRepository.authState,
        onboardingRepository.isOnboardingCompleted,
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
