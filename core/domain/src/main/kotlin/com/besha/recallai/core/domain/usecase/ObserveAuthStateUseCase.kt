package com.besha.recallai.core.domain.usecase

import com.besha.recallai.core.domain.repository.AuthRepository
import com.besha.recallai.core.model.AuthState
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/** Who is signed in, if anyone. Used by the app root and Profile. */
class ObserveAuthStateUseCase @Inject constructor(
    private val authRepository: AuthRepository,
) {
    operator fun invoke(): Flow<AuthState> = authRepository.authState
}
