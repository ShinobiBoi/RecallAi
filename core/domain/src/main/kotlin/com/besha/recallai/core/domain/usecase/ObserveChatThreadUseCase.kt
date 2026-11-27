package com.besha.recallai.core.domain.usecase

import com.besha.recallai.core.domain.repository.ChatRepository
import com.besha.recallai.core.model.ChatMessage
import com.besha.recallai.core.model.ChatScope
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/** The messages of one chat thread (Ask tab, document chat, and Detail's "Continue conversation"). */
class ObserveChatThreadUseCase @Inject constructor(
    private val chatRepository: ChatRepository,
) {
    operator fun invoke(scope: ChatScope): Flow<List<ChatMessage>> = chatRepository.observeThread(scope)
}
