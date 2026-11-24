package com.besha.recallai.feature.auth.domain

import com.besha.recallai.core.domain.util.Error

enum class NameValidationError : Error { EMPTY }

enum class EmailValidationError : Error { EMPTY, INVALID }

enum class PasswordValidationError : Error { EMPTY, TOO_SHORT }

/** Which password rule applies: sign-up enforces the policy, sign-in only needs something typed. */
enum class PasswordCheck { NEW, EXISTING }

object PasswordPolicy {
    /** Counted in Unicode code points, so an emoji counts as one character, like the user sees it. */
    const val MIN_LENGTH = 8
    const val MAX_STRENGTH = 3
}

/** Length as the user perceives it (code points, not UTF-16 units). */
internal fun String.codePointLength(): Int = codePointCount(0, length)
