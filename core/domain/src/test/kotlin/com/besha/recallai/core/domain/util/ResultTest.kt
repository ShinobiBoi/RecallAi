package com.besha.recallai.core.domain.util

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import org.junit.jupiter.api.Test

/* Break vectors: map on an error must not run the transform; callbacks fire on exactly one branch. */
class ResultTest {

    private val success: Result<Int, DataError> = Result.Success(2)
    private val failure: Result<Int, DataError> = Result.Error(DataError.Network.NO_INTERNET)

    @Test
    fun `map transforms success and passes an error through untouched`() {
        var transformed = false
        assertThat(success.map { it * 10 }).isEqualTo(Result.Success(20))
        assertThat(failure.map { transformed = true; it * 10 }).isEqualTo(Result.Error(DataError.Network.NO_INTERNET))
        assertThat(transformed).isFalse()
    }

    @Test
    fun `onSuccess and onFailure fire on exactly one branch and return the same result`() {
        var successCalls = 0
        var failureCalls = 0

        val chained = failure.onSuccess { successCalls++ }.onFailure { failureCalls++ }

        assertThat(chained).isEqualTo(failure)
        assertThat(successCalls).isEqualTo(0)
        assertThat(failureCalls).isEqualTo(1)
    }

    @Test
    fun `asEmptyResult keeps the error and drops the data`() {
        assertThat(success.asEmptyResult()).isEqualTo(Result.Success(Unit))
        assertThat(failure.asEmptyResult() is Result.Error).isTrue()
    }
}
