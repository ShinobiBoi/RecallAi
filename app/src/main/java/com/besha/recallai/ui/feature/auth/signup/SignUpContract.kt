package com.besha.recallai.ui.feature.auth.signup

import com.besha.recallai.core.presentation.UiText

data class SignUpState(
    val name: String = "",
    val email: String = "",
    val password: String = "",
    val isPasswordVisible: Boolean = false,
    val hasAcceptedTerms: Boolean = false,
    val isLoading: Boolean = false,
    val nameError: UiText? = null,
    val emailError: UiText? = null,
    val passwordError: UiText? = null,
    val termsError: UiText? = null,
    val showConfirmEmailDialog: Boolean = false,
) {
    /** 0..3, see AuthValidator.passwordStrength. Shown once the user starts typing. */
    val passwordStrength: Int
        get() = com.besha.recallai.domain.validation.AuthValidator.passwordStrength(password)
}

sealed interface SignUpAction {
    data class OnNameChange(val name: String) : SignUpAction
    data class OnEmailChange(val email: String) : SignUpAction
    data class OnPasswordChange(val password: String) : SignUpAction
    data object OnTogglePasswordVisibility : SignUpAction
    data class OnTermsCheckedChange(val checked: Boolean) : SignUpAction
    data object OnCreateAccountClick : SignUpAction
    data object OnConfirmEmailDismiss : SignUpAction
    data object OnSignInClick : SignUpAction
    data object OnBackClick : SignUpAction
}

sealed interface SignUpEvent {
    data class Error(val message: UiText) : SignUpEvent

    /** Account created but email confirmation is required: go back to sign in. */
    data object NavigateToSignIn : SignUpEvent
}
