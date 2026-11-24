package com.besha.recallai.feature.auth.domain.usecase

import com.besha.recallai.feature.auth.domain.PasswordPolicy
import com.besha.recallai.feature.auth.domain.codePointLength
import javax.inject.Inject

/** 0 = too short, 1 = weak (length only), 2 = good (digit or symbol), 3 = strong (digit and symbol). */
class GetPasswordStrengthUseCase @Inject constructor() {
    operator fun invoke(password: String): Int {
        if (password.codePointLength() < PasswordPolicy.MIN_LENGTH) return 0
        val hasDigit = password.any { it.isDigit() }
        val hasSymbol = password.any { !it.isLetterOrDigit() && !it.isWhitespace() }
        return 1 + (if (hasDigit) 1 else 0) + (if (hasSymbol) 1 else 0)
    }
}
