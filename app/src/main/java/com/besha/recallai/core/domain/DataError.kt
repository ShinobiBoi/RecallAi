package com.besha.recallai.core.domain

sealed interface DataError : Error {

    enum class Network : DataError {
        NO_INTERNET,
        TIMEOUT,
        SERVER,
        UNKNOWN,
    }

    enum class Auth : DataError {
        INVALID_CREDENTIALS,
        EMAIL_TAKEN,
        WEAK_PASSWORD,
        EMAIL_NOT_CONFIRMED,
        RATE_LIMITED,
    }
}
