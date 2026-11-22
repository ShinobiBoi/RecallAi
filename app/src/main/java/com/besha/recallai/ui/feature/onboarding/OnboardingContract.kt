package com.besha.recallai.ui.feature.onboarding

data class OnboardingState(
    val isFinishing: Boolean = false,
)

sealed interface OnboardingAction {
    /** "Skip" on any page: done, go to Sign in. */
    data object OnSkipClick : OnboardingAction

    /** "Get started" on the last page: done, go to Sign up. */
    data object OnGetStartedClick : OnboardingAction
}

sealed interface OnboardingEvent {
    data object NavigateToSignIn : OnboardingEvent
    data object NavigateToSignUp : OnboardingEvent
}
