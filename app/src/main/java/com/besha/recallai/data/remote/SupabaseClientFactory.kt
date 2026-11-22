package com.besha.recallai.data.remote

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest

object SupabaseClientFactory {
    fun create(url: String, publishableKey: String): SupabaseClient =
        createSupabaseClient(supabaseUrl = url, supabaseKey = publishableKey) {
            // Sessions are persisted and auto-refreshed by auth-kt's default session manager.
            install(Auth)
            install(Postgrest)
        }
}
