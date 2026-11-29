package com.besha.recallai.core.data.di

import com.besha.recallai.core.data.auth.AuthRepositoryImpl
import com.besha.recallai.core.data.chat.ChatRepositoryImpl
import com.besha.recallai.core.data.collection.CollectionRepositoryImpl
import com.besha.recallai.core.data.document.DocumentRepositoryImpl
import com.besha.recallai.core.data.onboarding.OnboardingRepositoryImpl
import com.besha.recallai.core.data.pdf.PdfRepositoryImpl
import com.besha.recallai.core.data.search.SearchRepositoryImpl
import com.besha.recallai.core.domain.repository.AuthRepository
import com.besha.recallai.core.domain.repository.ChatRepository
import com.besha.recallai.core.domain.repository.CollectionRepository
import com.besha.recallai.core.domain.repository.DocumentRepository
import com.besha.recallai.core.domain.repository.OnboardingRepository
import com.besha.recallai.core.domain.repository.PdfRepository
import com.besha.recallai.core.domain.repository.SearchRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal abstract class DataModule {

    @Binds
    @Singleton
    abstract fun bindAuthRepository(impl: AuthRepositoryImpl): AuthRepository

    @Binds
    @Singleton
    abstract fun bindOnboardingRepository(impl: OnboardingRepositoryImpl): OnboardingRepository

    @Binds
    @Singleton
    abstract fun bindDocumentRepository(impl: DocumentRepositoryImpl): DocumentRepository

    @Binds
    @Singleton
    abstract fun bindSearchRepository(impl: SearchRepositoryImpl): SearchRepository

    @Binds
    @Singleton
    abstract fun bindChatRepository(impl: ChatRepositoryImpl): ChatRepository

    @Binds
    @Singleton
    abstract fun bindCollectionRepository(impl: CollectionRepositoryImpl): CollectionRepository

    @Binds
    @Singleton
    abstract fun bindPdfRepository(impl: PdfRepositoryImpl): PdfRepository
}
