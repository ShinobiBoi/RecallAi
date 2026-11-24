package com.besha.recallai.core.domain.util

/**
 * Why a sign-in or sign-up failed. Lives in core (not feature:auth) because the shared
 * [com.besha.recallai.core.domain.repository.AuthRepository] returns it.
 */
sealed interface AuthError : Error {

    /** The server understood the request and said no. */
    enum class Rejected : AuthError {
        INVALID_CREDENTIALS,
        EMAIL_TAKEN,
        WEAK_PASSWORD,
        EMAIL_NOT_CONFIRMED,
    }

    /** The request itself failed (offline, timeout, rate limit, server error, ...). */
    data class Network(val error: DataError.Network) : AuthError
}
