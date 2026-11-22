package com.besha.recallai.domain.repository

import com.besha.recallai.core.domain.DataError
import com.besha.recallai.core.domain.EmptyResult
import com.besha.recallai.core.domain.Result
import com.besha.recallai.domain.model.AuthState
import com.besha.recallai.domain.model.SignUpOutcome
import kotlinx.coroutines.flow.Flow

interface AuthRepository {
    val authState: Flow<AuthState>

    suspend fun signIn(email: String, password: String): EmptyResult<DataError>

    suspend fun signUp(name: String, email: String, password: String): Result<SignUpOutcome, DataError>

    suspend fun signOut(): EmptyResult<DataError>
}
