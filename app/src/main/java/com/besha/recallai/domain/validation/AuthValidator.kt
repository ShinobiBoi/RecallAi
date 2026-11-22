package com.besha.recallai.domain.validation

enum class EmailError { EMPTY, INVALID }

enum class PasswordError { EMPTY, TOO_SHORT }

object AuthValidator {

    const val MIN_PASSWORD_LENGTH = 8
    const val MAX_STRENGTH = 3

    // Deliberately loose: one "@", no whitespace, a dot in the domain with a 2+ char ending.
    // The server is the final authority on deliverability.
    private val emailRegex = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]{2,}$")

    fun validateEmail(email: String): EmailError? {
        val trimmed = email.trim()
        return when {
            trimmed.isEmpty() -> EmailError.EMPTY
            !emailRegex.matches(trimmed) -> EmailError.INVALID
            else -> null
        }
    }

    /** For sign-up: enforces the minimum length. */
    fun validateNewPassword(password: String): PasswordError? = when {
        password.isEmpty() -> PasswordError.EMPTY
        password.length < MIN_PASSWORD_LENGTH -> PasswordError.TOO_SHORT
        else -> null
    }

    /** For sign-in: existing passwords only need to be present. */
    fun validateExistingPassword(password: String): PasswordError? =
        if (password.isEmpty()) PasswordError.EMPTY else null

    fun isNameValid(name: String): Boolean = name.isNotBlank()

    /**
     * 0 = too short, 1 = weak (length only), 2 = good (digit or symbol), 3 = strong (digit and symbol).
     */
    fun passwordStrength(password: String): Int {
        if (password.length < MIN_PASSWORD_LENGTH) return 0
        val hasDigit = password.any { it.isDigit() }
        val hasSymbol = password.any { !it.isLetterOrDigit() && !it.isWhitespace() }
        return 1 + (if (hasDigit) 1 else 0) + (if (hasSymbol) 1 else 0)
    }
}
