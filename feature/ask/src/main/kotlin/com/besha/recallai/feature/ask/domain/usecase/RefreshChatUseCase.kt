package com.besha.recallai.feature.ask.domain.usecase

import com.besha.recallai.core.domain.repository.ChatRepository
import com.besha.recallai.core.domain.util.DataError
import com.besha.recallai.core.domain.util.EmptyResult
import com.besha.recallai.core.model.ChatScope
import javax.inject.Inject

internal class RefreshChatUseCase @Inject constructor(
    private val chatRepository: ChatRepository,
) {
    suspend operator fun invoke(scope: ChatScope): EmptyResult<DataError.Network> =
        chatRepository.refreshThread(scope)
}
