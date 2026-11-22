package com.besha.recallai.ui.feature.auth

import com.besha.recallai.R
import com.besha.recallai.core.presentation.UiText
import com.besha.recallai.domain.validation.AuthValidator
import com.besha.recallai.domain.validation.EmailError
import com.besha.recallai.domain.validation.PasswordError

fun EmailError.toUiText(): UiText = UiText.StringResource(
    when (this) {
        EmailError.EMPTY -> R.string.error_email_empty
        EmailError.INVALID -> R.string.error_email_invalid
    }
)

fun PasswordError.toUiText(): UiText = when (this) {
    PasswordError.EMPTY -> UiText.StringResource(R.string.error_password_empty)
    PasswordError.TOO_SHORT -> UiText.StringResource(
        R.string.error_password_too_short,
        arrayOf(AuthValidator.MIN_PASSWORD_LENGTH),
    )
}
