package com.besha.recallai.feature.auth.presentation.signup

import com.besha.recallai.core.designsystem.util.UiText

internal data class SignUpState(
    val name: String = "",
    val email: String = "",
    val password: String = "",
    /** 0..PasswordPolicy.MAX_STRENGTH. Shown once the user starts typing a password. */
    val passwordStrength: Int = 0,
    val isPasswordVisible: Boolean = false,
    val hasAcceptedTerms: Boolean = false,
    val isLoading: Boolean = false,
    val nameError: UiText? = null,
    val emailError: UiText? = null,
    val passwordError: UiText? = null,
    val termsError: UiText? = null,
    val showConfirmEmailDialog: Boolean = false,
)

internal sealed interface SignUpAction {
    data class OnNameChange(val name: String) : SignUpAction
    data class OnEmailChange(val email: String) : SignUpAction
    data class OnPasswordChange(val password: String) : SignUpAction
    data object OnTogglePasswordVisibility : SignUpAction
    data class OnTermsCheckedChange(val checked: Boolean) : SignUpAction
    data object OnCreateAccountClick : SignUpAction
    data object OnConfirmEmailDismiss : SignUpAction
}

/** Only the server error needs an event: the confirm-email dialog lives in state. */
internal sealed interface SignUpEvent {
    data class Error(val message: UiText) : SignUpEvent
}
