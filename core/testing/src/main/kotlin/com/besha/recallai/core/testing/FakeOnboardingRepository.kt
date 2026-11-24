package com.besha.recallai.core.testing

import com.besha.recallai.core.domain.repository.OnboardingRepository
import com.besha.recallai.core.domain.util.DataError
import com.besha.recallai.core.domain.util.EmptyResult
import com.besha.recallai.core.domain.util.Result
import kotlinx.coroutines.flow.MutableStateFlow

class FakeOnboardingRepository(completed: Boolean = false) : OnboardingRepository {

    override val isOnboardingCompleted = MutableStateFlow(completed)

    /** Set to an error to simulate a DataStore write failure (the flag then stays false). */
    var markResult: EmptyResult<DataError.Local> = Result.Success(Unit)

    var markCalls = 0
        private set

    override suspend fun markOnboardingCompleted(): EmptyResult<DataError.Local> {
        markCalls++
        if (markResult is Result.Success) isOnboardingCompleted.value = true
        return markResult
    }
}
