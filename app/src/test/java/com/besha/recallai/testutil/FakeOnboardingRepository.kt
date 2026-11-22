package com.besha.recallai.testutil

import com.besha.recallai.domain.repository.OnboardingRepository
import kotlinx.coroutines.flow.MutableStateFlow

class FakeOnboardingRepository(completed: Boolean = false) : OnboardingRepository {

    override val isOnboardingCompleted = MutableStateFlow(completed)

    var markCalls = 0
        private set

    override suspend fun markOnboardingCompleted() {
        markCalls++
        isOnboardingCompleted.value = true
    }
}
