package com.besha.recallai.core.designsystem.util

import com.besha.recallai.core.designsystem.R
import com.besha.recallai.core.domain.util.DataError

fun DataError.toUiText(): UiText = UiText.StringResource(
    when (this) {
        DataError.Network.NO_INTERNET -> R.string.error_no_internet
        DataError.Network.REQUEST_TIMEOUT -> R.string.error_timeout
        DataError.Network.TOO_MANY_REQUESTS -> R.string.error_rate_limited
        DataError.Network.UNAUTHORIZED -> R.string.error_unauthorized
        DataError.Network.PAYLOAD_TOO_LARGE -> R.string.error_payload_too_large
        DataError.Network.SERVER_ERROR,
        DataError.Network.SERVICE_UNAVAILABLE -> R.string.error_server
        DataError.Network.BAD_REQUEST,
        DataError.Network.FORBIDDEN,
        DataError.Network.NOT_FOUND,
        DataError.Network.CONFLICT,
        DataError.Network.SERIALIZATION,
        DataError.Network.UNKNOWN -> R.string.error_unknown
        DataError.Local.DISK_FULL -> R.string.error_disk_full
        DataError.Local.NOT_FOUND,
        DataError.Local.UNKNOWN -> R.string.error_unknown
    }
)
