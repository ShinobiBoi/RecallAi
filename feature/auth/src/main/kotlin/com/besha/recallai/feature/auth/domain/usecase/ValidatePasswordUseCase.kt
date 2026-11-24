package com.besha.recallai.feature.auth.domain.usecase

import com.besha.recallai.core.domain.util.EmptyResult
import com.besha.recallai.core.domain.util.Result
import com.besha.recallai.feature.auth.domain.PasswordCheck
import com.besha.recallai.feature.auth.domain.PasswordPolicy
import com.besha.recallai.feature.auth.domain.PasswordValidationError
import com.besha.recallai.feature.auth.domain.codePointLength
import javax.inject.Inject

class ValidatePasswordUseCase @Inject constructor() {
    operator fun invoke(password: String, check: PasswordCheck): EmptyResult<PasswordValidationError> = when {
        password.isEmpty() -> Result.Error(PasswordValidationError.EMPTY)
        check == PasswordCheck.NEW && password.codePointLength() < PasswordPolicy.MIN_LENGTH ->
            Result.Error(PasswordValidationError.TOO_SHORT)
        else -> Result.Success(Unit)
    }
}
