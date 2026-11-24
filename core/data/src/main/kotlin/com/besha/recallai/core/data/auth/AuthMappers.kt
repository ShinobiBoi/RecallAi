package com.besha.recallai.core.data.auth

import com.besha.recallai.core.model.User
import io.github.jan.supabase.auth.user.UserInfo
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

internal fun UserInfo.toDomain() = User(
    id = id,
    email = email.orEmpty(),
    name = userMetadata?.get(AuthRemoteDataSource.FULL_NAME_KEY)
        ?.jsonPrimitive?.contentOrNull
        ?.takeIf { it.isNotBlank() },
)
