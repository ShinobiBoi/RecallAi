package com.besha.recallai.core.domain.repository

import com.besha.recallai.core.domain.util.DataError
import com.besha.recallai.core.domain.util.EmptyResult
import kotlinx.coroutines.flow.Flow

/** Remembers whether this install has already seen the first-run onboarding. */
interface OnboardingRepository {
    val isOnboardingCompleted: Flow<Boolean>

    suspend fun markOnboardingCompleted(): EmptyResult<DataError.Local>
}
