package com.besha.recallai.feature.onboarding.presentation

internal data class OnboardingState(
    val isFinishing: Boolean = false,
)

internal sealed interface OnboardingAction {
    /** "Skip" on any page: done, go to Sign in. */
    data object OnSkipClick : OnboardingAction

    /** "Get started" on the last page: done, go to Sign up. */
    data object OnGetStartedClick : OnboardingAction
}

internal sealed interface OnboardingEvent {
    data object NavigateToSignIn : OnboardingEvent
    data object NavigateToSignUp : OnboardingEvent
}
