package com.besha.recallai.core.data.auth

import com.besha.recallai.core.data.network.safeSupabaseCall
import com.besha.recallai.core.data.network.toNetworkError
import com.besha.recallai.core.domain.util.AuthError
import com.besha.recallai.core.domain.util.DataError
import com.besha.recallai.core.domain.util.EmptyResult
import com.besha.recallai.core.domain.util.Result
import com.besha.recallai.core.domain.util.asEmptyResult
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.auth.user.UserInfo
import io.github.jan.supabase.exceptions.RestException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import javax.inject.Inject

/** The one source for auth: Supabase Auth through supabase-kt. */
internal class AuthRemoteDataSource @Inject constructor(
    private val client: SupabaseClient,
) {
    val sessionStatus: Flow<SessionStatus> = client.auth.sessionStatus

    fun currentUser(): UserInfo? = client.auth.currentUserOrNull()

    suspend fun signIn(email: String, password: String): EmptyResult<AuthError> =
        safeAuthCall {
            client.auth.signInWith(Email) {
                this.email = email
                this.password = password
            }
        }

    /** Returns true when Supabase started a session right away ("Confirm email" off). */
    suspend fun signUp(name: String, email: String, password: String): Result<Boolean, AuthError> =
        safeAuthCall {
            client.auth.signUpWith(Email) {
                this.email = email
                this.password = password
                data = buildJsonObject { put(FULL_NAME_KEY, name) }
            }
            client.auth.currentSessionOrNull() != null
        }

    suspend fun signOut(): EmptyResult<DataError.Network> =
        safeSupabaseCall { client.auth.signOut() }.asEmptyResult()

    /** Like [safeSupabaseCall], but turns the auth server's error codes into [AuthError.Rejected]. */
    private suspend inline fun <T> safeAuthCall(execute: () -> T): Result<T, AuthError> =
        try {
            Result.Success(execute())
        } catch (e: CancellationException) {
            throw e
        } catch (e: RestException) {
            Result.Error(e.toAuthError())
        } catch (e: Exception) {
            Result.Error(AuthError.Network(e.toNetworkError()))
        }

    private fun RestException.toAuthError(): AuthError {
        val code = error.lowercase()
        return when {
            statusCode == 429 || code.startsWith("over_") -> AuthError.Network(DataError.Network.TOO_MANY_REQUESTS)
            code == "invalid_credentials" || code == "invalid_grant" -> AuthError.Rejected.INVALID_CREDENTIALS
            code == "email_exists" || code == "user_already_exists" -> AuthError.Rejected.EMAIL_TAKEN
            code == "weak_password" -> AuthError.Rejected.WEAK_PASSWORD
            code == "email_not_confirmed" -> AuthError.Rejected.EMAIL_NOT_CONFIRMED
            else -> AuthError.Network(statusCode.toNetworkError())
        }
    }

    companion object {
        const val FULL_NAME_KEY = "full_name"
    }
}
