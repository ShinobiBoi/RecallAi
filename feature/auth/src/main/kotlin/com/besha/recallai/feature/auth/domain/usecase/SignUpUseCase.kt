package com.besha.recallai.feature.auth.domain.usecase

import com.besha.recallai.core.domain.repository.AuthRepository
import com.besha.recallai.core.domain.util.AuthError
import com.besha.recallai.core.domain.util.Result
import com.besha.recallai.core.model.SignUpOutcome
import javax.inject.Inject

class SignUpUseCase @Inject constructor(
    private val authRepository: AuthRepository,
) {
    suspend operator fun invoke(name: String, email: String, password: String): Result<SignUpOutcome, AuthError> =
        authRepository.signUp(name, email, password)
}
