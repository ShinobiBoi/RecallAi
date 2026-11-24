package com.besha.recallai.core.domain.repository

import com.besha.recallai.core.domain.util.AuthError
import com.besha.recallai.core.domain.util.DataError
import com.besha.recallai.core.domain.util.EmptyResult
import com.besha.recallai.core.domain.util.Result
import com.besha.recallai.core.model.AuthState
import com.besha.recallai.core.model.SignUpOutcome
import kotlinx.coroutines.flow.Flow

interface AuthRepository {
    val authState: Flow<AuthState>

    suspend fun signIn(email: String, password: String): EmptyResult<AuthError>

    suspend fun signUp(name: String, email: String, password: String): Result<SignUpOutcome, AuthError>

    suspend fun signOut(): EmptyResult<DataError.Network>
}
