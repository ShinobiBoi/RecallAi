package com.besha.recallai.feature.auth.domain.usecase

import com.besha.recallai.core.domain.util.EmptyResult
import com.besha.recallai.core.domain.util.Result
import com.besha.recallai.feature.auth.domain.NameValidationError
import javax.inject.Inject

class ValidateNameUseCase @Inject constructor() {
    operator fun invoke(name: String): EmptyResult<NameValidationError> =
        if (name.isBlank()) Result.Error(NameValidationError.EMPTY) else Result.Success(Unit)
}
