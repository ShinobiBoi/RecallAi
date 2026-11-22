package com.besha.recallai.domain.repository

import kotlinx.coroutines.flow.Flow

/** Remembers whether this install has already seen the first-run onboarding. */
interface OnboardingRepository {
    val isOnboardingCompleted: Flow<Boolean>

    suspend fun markOnboardingCompleted()
}
