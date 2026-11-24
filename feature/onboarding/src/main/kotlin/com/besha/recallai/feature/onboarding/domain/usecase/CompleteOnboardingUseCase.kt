package com.besha.recallai.feature.onboarding.domain.usecase

import com.besha.recallai.core.domain.repository.OnboardingRepository
import com.besha.recallai.core.domain.util.DataError
import com.besha.recallai.core.domain.util.EmptyResult
import javax.inject.Inject

/** Remembers that this install has seen onboarding, so the next launch opens on Sign in. */
class CompleteOnboardingUseCase @Inject constructor(
    private val onboardingRepository: OnboardingRepository,
) {
    suspend operator fun invoke(): EmptyResult<DataError.Local> = onboardingRepository.markOnboardingCompleted()
}
