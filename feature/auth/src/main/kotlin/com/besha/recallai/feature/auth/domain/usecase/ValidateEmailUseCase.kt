package com.besha.recallai.feature.auth.domain.usecase

import com.besha.recallai.core.domain.util.EmptyResult
import com.besha.recallai.core.domain.util.Result
import com.besha.recallai.feature.auth.domain.EmailValidationError
import javax.inject.Inject

class ValidateEmailUseCase @Inject constructor() {
    operator fun invoke(email: String): EmptyResult<EmailValidationError> {
        val trimmed = email.trim()
        return when {
            trimmed.isEmpty() -> Result.Error(EmailValidationError.EMPTY)
            !EMAIL_REGEX.matches(trimmed) -> Result.Error(EmailValidationError.INVALID)
            else -> Result.Success(Unit)
        }
    }

    private companion object {
        // Deliberately loose: one "@", a dot in the domain with a 2+ char ending, and no whitespace,
        // control or invisible format characters (e.g. a pasted zero-width space). The server has the final say.
        private const val PART = "[^@\\p{javaWhitespace}\\p{Z}\\p{Cc}\\p{Cf}]"
        val EMAIL_REGEX = Regex("^$PART+@$PART+\\.$PART{2,}$")
    }
}
