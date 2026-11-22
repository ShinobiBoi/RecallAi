package com.besha.recallai.domain.model

data class User(
    val id: String,
    val email: String,
    val name: String?,
)

sealed interface AuthState {
    /** Session is still being restored from storage. */
    data object Loading : AuthState
    data object SignedOut : AuthState
    data class SignedIn(val user: User) : AuthState
}

enum class SignUpOutcome {
    /** Account created and a session is active. */
    SIGNED_IN,

    /** Account created; the user must confirm their email before signing in. */
    CONFIRM_EMAIL,
}
