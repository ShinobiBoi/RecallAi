package com.besha.recallai.feature.ask.domain.usecase

import com.besha.recallai.core.domain.repository.ChatRepository
import com.besha.recallai.core.model.ChatScope
import com.besha.recallai.core.model.ChatStreamEvent
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

internal class AskQuestionUseCase @Inject constructor(
    private val chatRepository: ChatRepository,
) {
    operator fun invoke(scope: ChatScope, question: String): Flow<ChatStreamEvent> =
        chatRepository.ask(scope, question)
}
