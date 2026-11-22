package com.besha.recallai.data.auth

import com.besha.recallai.core.domain.DataError
import com.besha.recallai.core.domain.EmptyResult
import com.besha.recallai.core.domain.Result
import com.besha.recallai.core.domain.asEmptyResult
import com.besha.recallai.domain.model.AuthState
import com.besha.recallai.domain.model.SignUpOutcome
import com.besha.recallai.domain.model.User
import com.besha.recallai.domain.repository.AuthRepository
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.auth.user.UserInfo
import io.github.jan.supabase.exceptions.HttpRequestException
import io.github.jan.supabase.exceptions.RestException
import io.ktor.client.plugins.HttpRequestTimeoutException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.IOException

class SupabaseAuthRepository(
    private val client: SupabaseClient,
) : AuthRepository {

    override val authState: Flow<AuthState> = client.auth.sessionStatus
        .map { status ->
            when (status) {
                is SessionStatus.Initializing -> AuthState.Loading
                is SessionStatus.NotAuthenticated -> AuthState.SignedOut
                is SessionStatus.Authenticated -> signedIn(status.session.user)
                // Refresh failed (e.g. offline with an expired token): keep the stored user signed in.
                is SessionStatus.RefreshFailure -> signedIn(null)
            }
        }
        .distinctUntilChanged()

    override suspend fun signIn(email: String, password: String): EmptyResult<DataError> =
        safeAuthCall {
            client.auth.signInWith(Email) {
                this.email = email.trim()
                this.password = password
            }
        }.asEmptyResult()

    override suspend fun signUp(
        name: String,
        email: String,
        password: String,
    ): Result<SignUpOutcome, DataError> = safeAuthCall {
        client.auth.signUpWith(Email) {
            this.email = email.trim()
            this.password = password
            data = buildJsonObject { put(FULL_NAME_KEY, name.trim()) }
        }
        // With "Confirm email" off Supabase returns a session right away; with it on, no session.
        if (client.auth.currentSessionOrNull() != null) SignUpOutcome.SIGNED_IN else SignUpOutcome.CONFIRM_EMAIL
    }

    override suspend fun signOut(): EmptyResult<DataError> =
        safeAuthCall { client.auth.signOut() }.asEmptyResult()

    private fun signedIn(sessionUser: UserInfo?): AuthState {
        val user = sessionUser ?: client.auth.currentUserOrNull() ?: return AuthState.SignedOut
        return AuthState.SignedIn(user.toDomain())
    }

    private fun UserInfo.toDomain() = User(
        id = id,
        email = email.orEmpty(),
        name = userMetadata?.get(FULL_NAME_KEY)?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() },
    )

    private suspend fun <T> safeAuthCall(block: suspend () -> T): Result<T, DataError> = try {
        Result.Success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: RestException) {
        Result.Error(e.toDataError())
    } catch (e: HttpRequestTimeoutException) {
        Result.Error(DataError.Network.TIMEOUT)
    } catch (e: HttpRequestException) {
        Result.Error(DataError.Network.NO_INTERNET)
    } catch (e: IOException) {
        Result.Error(DataError.Network.NO_INTERNET)
    } catch (e: Exception) {
        Result.Error(DataError.Network.UNKNOWN)
    }

    private fun RestException.toDataError(): DataError {
        val code = error.lowercase()
        return when {
            statusCode == 429 || code.startsWith("over_") -> DataError.Auth.RATE_LIMITED
            code == "invalid_credentials" || code == "invalid_grant" -> DataError.Auth.INVALID_CREDENTIALS
            code == "email_exists" || code == "user_already_exists" -> DataError.Auth.EMAIL_TAKEN
            code == "weak_password" -> DataError.Auth.WEAK_PASSWORD
            code == "email_not_confirmed" -> DataError.Auth.EMAIL_NOT_CONFIRMED
            statusCode >= 500 -> DataError.Network.SERVER
            else -> DataError.Network.UNKNOWN
        }
    }

    private companion object {
        const val FULL_NAME_KEY = "full_name"
    }
}
