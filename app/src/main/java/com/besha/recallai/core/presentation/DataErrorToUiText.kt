package com.besha.recallai.core.presentation

import com.besha.recallai.R
import com.besha.recallai.core.domain.DataError

fun DataError.toUiText(): UiText = UiText.StringResource(
    when (this) {
        DataError.Network.NO_INTERNET -> R.string.error_no_internet
        DataError.Network.TIMEOUT -> R.string.error_timeout
        DataError.Network.SERVER -> R.string.error_server
        DataError.Network.UNKNOWN -> R.string.error_unknown
        DataError.Auth.INVALID_CREDENTIALS -> R.string.error_invalid_credentials
        DataError.Auth.EMAIL_TAKEN -> R.string.error_email_taken
        DataError.Auth.WEAK_PASSWORD -> R.string.error_weak_password
        DataError.Auth.EMAIL_NOT_CONFIRMED -> R.string.error_email_not_confirmed
        DataError.Auth.RATE_LIMITED -> R.string.error_rate_limited
    }
)
