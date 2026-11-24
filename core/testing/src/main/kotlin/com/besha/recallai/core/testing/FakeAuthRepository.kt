package com.besha.recallai.core.testing

import com.besha.recallai.core.domain.repository.AuthRepository
import com.besha.recallai.core.domain.util.AuthError
import com.besha.recallai.core.domain.util.DataError
import com.besha.recallai.core.domain.util.EmptyResult
import com.besha.recallai.core.domain.util.Result
import com.besha.recallai.core.model.AuthState
import com.besha.recallai.core.model.SignUpOutcome
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow

class FakeAuthRepository : AuthRepository {

    override val authState = MutableStateFlow<AuthState>(AuthState.SignedOut)

    var signInResult: EmptyResult<AuthError> = Result.Success(Unit)
    var signUpResult: Result<SignUpOutcome, AuthError> = Result.Success(SignUpOutcome.SIGNED_IN)
    var signOutResult: EmptyResult<DataError.Network> = Result.Success(Unit)

    /** When set, calls suspend until completed — lets tests observe the loading state. */
    var gate: CompletableDeferred<Unit>? = null

    val signInCalls = mutableListOf<Pair<String, String>>()
    val signUpCalls = mutableListOf<Triple<String, String, String>>()
    var signOutCalls = 0
        private set

    override suspend fun signIn(email: String, password: String): EmptyResult<AuthError> {
        signInCalls += email to password
        gate?.await()
        return signInResult
    }

    override suspend fun signUp(name: String, email: String, password: String): Result<SignUpOutcome, AuthError> {
        signUpCalls += Triple(name, email, password)
        gate?.await()
        return signUpResult
    }

    override suspend fun signOut(): EmptyResult<DataError.Network> {
        signOutCalls++
        gate?.await()
        if (signOutResult is Result.Success) authState.value = AuthState.SignedOut
        return signOutResult
    }
}
