package com.besha.recallai.feature.auth.domain.usecase

import com.besha.recallai.core.domain.repository.AuthRepository
import com.besha.recallai.core.domain.util.AuthError
import com.besha.recallai.core.domain.util.EmptyResult
import com.besha.recallai.core.domain.util.Result
import javax.inject.Inject

/** On success the session flow switches the app to the signed-in graph. */
class SignInUseCase @Inject constructor(
    private val authRepository: AuthRepository,
) {
    suspend operator fun invoke(email: String, password: String): EmptyResult<AuthError> =
        authRepository.signIn(email, password)
}
