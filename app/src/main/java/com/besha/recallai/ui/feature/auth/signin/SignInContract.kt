package com.besha.recallai.ui.feature.auth.signin

import com.besha.recallai.core.presentation.UiText

data class SignInState(
    val email: String = "",
    val password: String = "",
    val isPasswordVisible: Boolean = false,
    val isLoading: Boolean = false,
    val emailError: UiText? = null,
    val passwordError: UiText? = null,
)

sealed interface SignInAction {
    data class OnEmailChange(val email: String) : SignInAction
    data class OnPasswordChange(val password: String) : SignInAction
    data object OnTogglePasswordVisibility : SignInAction
    data object OnSignInClick : SignInAction
    data object OnCreateAccountClick : SignInAction
}

sealed interface SignInEvent {
    data class Error(val message: UiText) : SignInEvent
}
