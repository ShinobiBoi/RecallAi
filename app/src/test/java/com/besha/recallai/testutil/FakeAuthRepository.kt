package com.besha.recallai.testutil

import com.besha.recallai.core.domain.DataError
import com.besha.recallai.core.domain.EmptyResult
import com.besha.recallai.core.domain.Result
import com.besha.recallai.domain.model.AuthState
import com.besha.recallai.domain.model.SignUpOutcome
import com.besha.recallai.domain.repository.AuthRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow

class FakeAuthRepository : AuthRepository {

    override val authState = MutableStateFlow<AuthState>(AuthState.SignedOut)

    var signInResult: EmptyResult<DataError> = Result.Success(Unit)
    var signUpResult: Result<SignUpOutcome, DataError> = Result.Success(SignUpOutcome.SIGNED_IN)
    var signOutResult: EmptyResult<DataError> = Result.Success(Unit)

    /** When set, calls suspend until completed — lets tests observe the loading state. */
    var gate: CompletableDeferred<Unit>? = null

    val signInCalls = mutableListOf<Pair<String, String>>()
    val signUpCalls = mutableListOf<Triple<String, String, String>>()
    var signOutCalls = 0
        private set

    override suspend fun signIn(email: String, password: String): EmptyResult<DataError> {
        signInCalls += email to password
        gate?.await()
        return signInResult
    }

    override suspend fun signUp(name: String, email: String, password: String): Result<SignUpOutcome, DataError> {
        signUpCalls += Triple(name, email, password)
        gate?.await()
        return signUpResult
    }

    override suspend fun signOut(): EmptyResult<DataError> {
        signOutCalls++
        gate?.await()
        if (signOutResult is Result.Success) authState.value = AuthState.SignedOut
        return signOutResult
    }
}
