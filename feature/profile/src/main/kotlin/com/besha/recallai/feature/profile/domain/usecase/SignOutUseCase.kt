package com.besha.recallai.feature.profile.domain.usecase

import com.besha.recallai.core.domain.repository.AuthRepository
import com.besha.recallai.core.domain.repository.DocumentRepository
import com.besha.recallai.core.domain.util.DataError
import com.besha.recallai.core.domain.util.EmptyResult
import com.besha.recallai.core.domain.util.onSuccess
import javax.inject.Inject

/**
 * On success the session flow switches the app back to the signed-out surface, and the local
 * document cache, PDF copies and pending uploads are cleared (PLAN §5).
 */
class SignOutUseCase @Inject constructor(
    private val authRepository: AuthRepository,
    private val documentRepository: DocumentRepository,
) {
    suspend operator fun invoke(): EmptyResult<DataError.Network> =
        authRepository.signOut().onSuccess { documentRepository.clearLocalData() }
}
