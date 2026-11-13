package com.aven.core.network.supabase

import javax.inject.Inject

class SupabaseAuthDataSource @Inject constructor() {
    suspend fun login(email: String, pass: String) {
        // Implementation with Supabase GoTrue SDK
    }

    suspend fun signUp(email: String, pass: String) {
        // Implementation with Supabase GoTrue SDK
    }
}
