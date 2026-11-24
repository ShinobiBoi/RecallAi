package com.besha.recallai.core.data.onboarding

import com.besha.recallai.core.domain.repository.OnboardingRepository
import com.besha.recallai.core.domain.util.DataError
import com.besha.recallai.core.domain.util.EmptyResult
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

internal class OnboardingRepositoryImpl @Inject constructor(
    private val local: OnboardingLocalDataSource,
) : OnboardingRepository {

    override val isOnboardingCompleted: Flow<Boolean> = local.isCompleted

    override suspend fun markOnboardingCompleted(): EmptyResult<DataError.Local> = local.markCompleted()
}
