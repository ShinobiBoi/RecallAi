package com.besha.recallai.feature.profile.domain.usecase

import com.besha.recallai.core.domain.repository.AuthRepository
import com.besha.recallai.core.domain.util.DataError
import com.besha.recallai.core.domain.util.EmptyResult
import javax.inject.Inject

/** On success the session flow switches the app back to the signed-out surface. */
class SignOutUseCase @Inject constructor(
    private val authRepository: AuthRepository,
) {
    suspend operator fun invoke(): EmptyResult<DataError.Network> = authRepository.signOut()
}
