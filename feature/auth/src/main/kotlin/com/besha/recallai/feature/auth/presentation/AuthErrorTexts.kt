package com.besha.recallai.feature.auth.presentation

import com.besha.recallai.core.designsystem.util.UiText
import com.besha.recallai.core.designsystem.util.toUiText
import com.besha.recallai.core.domain.util.AuthError
import com.besha.recallai.feature.auth.R
import com.besha.recallai.feature.auth.domain.EmailValidationError
import com.besha.recallai.feature.auth.domain.NameValidationError
import com.besha.recallai.feature.auth.domain.PasswordPolicy
import com.besha.recallai.feature.auth.domain.PasswordValidationError

internal fun NameValidationError.toUiText(): UiText = when (this) {
    NameValidationError.EMPTY -> UiText.StringResource(R.string.error_name_empty)
}

internal fun EmailValidationError.toUiText(): UiText = UiText.StringResource(
    when (this) {
        EmailValidationError.EMPTY -> R.string.error_email_empty
        EmailValidationError.INVALID -> R.string.error_email_invalid
    }
)

internal fun PasswordValidationError.toUiText(): UiText = when (this) {
    PasswordValidationError.EMPTY -> UiText.StringResource(R.string.error_password_empty)
    PasswordValidationError.TOO_SHORT -> UiText.StringResource(
        R.string.error_password_too_short,
        arrayOf(PasswordPolicy.MIN_LENGTH),
    )
}

internal fun AuthError.toUiText(): UiText = when (this) {
    AuthError.Rejected.INVALID_CREDENTIALS -> UiText.StringResource(R.string.error_invalid_credentials)
    AuthError.Rejected.EMAIL_TAKEN -> UiText.StringResource(R.string.error_email_taken)
    AuthError.Rejected.WEAK_PASSWORD -> UiText.StringResource(R.string.error_weak_password)
    AuthError.Rejected.EMAIL_NOT_CONFIRMED -> UiText.StringResource(R.string.error_email_not_confirmed)
    is AuthError.Network -> error.toUiText()
}
