package com.besha.recallai.core.data.network

import com.besha.recallai.core.data.log.DataLog
import com.besha.recallai.core.domain.util.DataError
import com.besha.recallai.core.domain.util.Result
import io.github.jan.supabase.exceptions.HttpRequestException
import io.github.jan.supabase.exceptions.RestException
import io.ktor.client.plugins.HttpRequestTimeoutException
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerializationException
import java.io.IOException
import java.net.SocketTimeoutException

/**
 * The supabase-kt counterpart of the skill's Retrofit `safeCall`: runs [execute] and maps every
 * expected failure to a [DataError.Network]. Coroutine cancellation is always rethrown.
 */
internal suspend inline fun <T> safeSupabaseCall(execute: () -> T): Result<T, DataError.Network> =
    try {
        Result.Success(execute())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        val error = e.toNetworkError()
        // The exception message carries the server's reason, e.g. "permission denied for table documents".
        DataLog.w(DataLog.NET, "Supabase call failed -> $error (${e::class.simpleName}): ${e.message}", e)
        Result.Error(error)
    }

/** Timeouts are IOExceptions too, so they are matched first. */
internal fun Throwable.toNetworkError(): DataError.Network = when (this) {
    is RestException -> statusCode.toNetworkError()
    is HttpRequestTimeoutException, is SocketTimeoutException -> DataError.Network.REQUEST_TIMEOUT
    is HttpRequestException, is IOException -> DataError.Network.NO_INTERNET
    is SerializationException -> DataError.Network.SERIALIZATION
    else -> DataError.Network.UNKNOWN
}

internal fun Int.toNetworkError(): DataError.Network = when (this) {
    400 -> DataError.Network.BAD_REQUEST
    401 -> DataError.Network.UNAUTHORIZED
    403 -> DataError.Network.FORBIDDEN
    404 -> DataError.Network.NOT_FOUND
    408 -> DataError.Network.REQUEST_TIMEOUT
    409 -> DataError.Network.CONFLICT
    413 -> DataError.Network.PAYLOAD_TOO_LARGE
    429 -> DataError.Network.TOO_MANY_REQUESTS
    503 -> DataError.Network.SERVICE_UNAVAILABLE
    in 500..599 -> DataError.Network.SERVER_ERROR
    else -> DataError.Network.UNKNOWN
}
