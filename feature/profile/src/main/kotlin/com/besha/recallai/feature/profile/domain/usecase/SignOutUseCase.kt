package com.besha.recallai.feature.profile.domain.usecase

import com.besha.recallai.core.domain.repository.AuthRepository
import com.besha.recallai.core.domain.repository.ChatRepository
import com.besha.recallai.core.domain.repository.CollectionRepository
import com.besha.recallai.core.domain.repository.DocumentRepository
import com.besha.recallai.core.domain.repository.PdfRepository
import com.besha.recallai.core.domain.repository.SearchRepository
import com.besha.recallai.core.domain.util.DataError
import com.besha.recallai.core.domain.util.EmptyResult
import com.besha.recallai.core.domain.util.onSuccess
import javax.inject.Inject

/**
 * On success the session flow switches the app back to the signed-out surface, and the local
 * document cache, PDF copies, pending uploads, recent searches, cached chats and collections are cleared (PLAN §5).
 */
class SignOutUseCase @Inject constructor(
    private val authRepository: AuthRepository,
    private val documentRepository: DocumentRepository,
    private val searchRepository: SearchRepository,
    private val chatRepository: ChatRepository,
    private val collectionRepository: CollectionRepository,
    private val pdfRepository: PdfRepository,
) {
    suspend operator fun invoke(): EmptyResult<DataError.Network> =
        authRepository.signOut().onSuccess {
            documentRepository.clearLocalData()
            searchRepository.clearLocalData()
            chatRepository.clearLocalData()
            collectionRepository.clearLocalData()
            pdfRepository.clearCache()
        }
}
