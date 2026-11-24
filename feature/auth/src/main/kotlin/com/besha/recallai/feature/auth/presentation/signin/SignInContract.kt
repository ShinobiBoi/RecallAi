package com.besha.recallai.feature.auth.presentation.signin

import com.besha.recallai.core.designsystem.util.UiText

internal data class SignInState(
    val email: String = "",
    val password: String = "",
    val isPasswordVisible: Boolean = false,
    val isLoading: Boolean = false,
    val emailError: UiText? = null,
    val passwordError: UiText? = null,
)

internal sealed interface SignInAction {
    data class OnEmailChange(val email: String) : SignInAction
    data class OnPasswordChange(val password: String) : SignInAction
    data object OnTogglePasswordVisibility : SignInAction
    data object OnSignInClick : SignInAction
}

/** Only the server error needs an event: success is picked up by the app-wide session flow. */
internal sealed interface SignInEvent {
    data class Error(val message: UiText) : SignInEvent
}
