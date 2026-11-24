package com.besha.recallai.core.data.network

import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import com.besha.recallai.core.domain.util.DataError
import com.besha.recallai.core.domain.util.Result
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.SerializationException
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import java.io.IOException
import java.net.SocketTimeoutException

/*
 * Break vectors: cancellation swallowed as an error; a timeout reported as "offline" (it is an
 * IOException too); status codes at the edges of each range.
 */
class SafeSupabaseCallTest {

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource(
        "400, BAD_REQUEST", "401, UNAUTHORIZED", "403, FORBIDDEN", "404, NOT_FOUND",
        "408, REQUEST_TIMEOUT", "409, CONFLICT", "413, PAYLOAD_TOO_LARGE", "429, TOO_MANY_REQUESTS",
        "500, SERVER_ERROR", "503, SERVICE_UNAVAILABLE", "599, SERVER_ERROR",
        "418, UNKNOWN", "600, UNKNOWN", "302, UNKNOWN",
    )
    fun `status codes map to network errors`(code: Int, expected: DataError.Network) {
        assertThat(code.toNetworkError()).isEqualTo(expected)
    }

    @Test
    fun `a socket timeout is a timeout, not no-internet`() {
        assertThat(SocketTimeoutException().toNetworkError()).isEqualTo(DataError.Network.REQUEST_TIMEOUT)
        assertThat(IOException().toNetworkError()).isEqualTo(DataError.Network.NO_INTERNET)
    }

    @Test
    fun `serialization and unknown exceptions are told apart`() {
        assertThat(SerializationException("bad json").toNetworkError()).isEqualTo(DataError.Network.SERIALIZATION)
        assertThat(IllegalStateException().toNetworkError()).isEqualTo(DataError.Network.UNKNOWN)
    }

    @Test
    fun `success is wrapped and failures become typed errors`() = runTest {
        assertThat(safeSupabaseCall { 42 }).isEqualTo(Result.Success(42))
        assertThat(safeSupabaseCall { throw IOException() }).isEqualTo(Result.Error(DataError.Network.NO_INTERNET))
    }

    @Test
    fun `cancellation is rethrown, never turned into an error`() = runTest {
        assertFailure { safeSupabaseCall { throw CancellationException("cancelled") } }
            .isInstanceOf(CancellationException::class)
    }
}
