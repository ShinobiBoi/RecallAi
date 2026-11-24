package com.besha.recallai.core.data.auth

import com.besha.recallai.core.domain.repository.AuthRepository
import com.besha.recallai.core.domain.util.AuthError
import com.besha.recallai.core.domain.util.DataError
import com.besha.recallai.core.domain.util.EmptyResult
import com.besha.recallai.core.domain.util.Result
import com.besha.recallai.core.domain.util.map
import com.besha.recallai.core.model.AuthState
import com.besha.recallai.core.model.SignUpOutcome
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.auth.user.UserInfo
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject

internal class AuthRepositoryImpl @Inject constructor(
    private val remote: AuthRemoteDataSource,
) : AuthRepository {

    override val authState: Flow<AuthState> = remote.sessionStatus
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

    override suspend fun signIn(email: String, password: String): EmptyResult<AuthError> =
        remote.signIn(email.trim(), password)

    override suspend fun signUp(name: String, email: String, password: String): Result<SignUpOutcome, AuthError> =
        remote.signUp(name.trim(), email.trim(), password).map { hasSession ->
            if (hasSession) SignUpOutcome.SIGNED_IN else SignUpOutcome.CONFIRM_EMAIL
        }

    override suspend fun signOut(): EmptyResult<DataError.Network> = remote.signOut()

    private fun signedIn(sessionUser: UserInfo?): AuthState {
        val user = sessionUser ?: remote.currentUser() ?: return AuthState.SignedOut
        return AuthState.SignedIn(user.toDomain())
    }
}
