package com.aven.core.network.supabase

import io.github.jan.supabase.gotrue.SessionStatus
import io.github.jan.supabase.gotrue.auth
import io.github.jan.supabase.gotrue.user.UserInfo
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import io.github.jan.supabase.SupabaseClient

data class SupabaseUser(
    val id: String,
    val email: String?,
    val username: String?,
    val isEmailVerified: Boolean
)

sealed interface SupabaseSession {
    data object Loading : SupabaseSession
    data class Authenticated(val user: SupabaseUser) : SupabaseSession
    data object Unauthenticated : SupabaseSession
    data object NetworkError : SupabaseSession
}

internal fun SupabaseClient.authSessionFlow(): Flow<SupabaseSession> =
    auth.sessionStatus.map { status ->
        when (status) {
            is SessionStatus.Authenticated -> status.session.user
                ?.let { SupabaseSession.Authenticated(it.toSupabaseUser()) }
                ?: SupabaseSession.Unauthenticated
            SessionStatus.LoadingFromStorage -> SupabaseSession.Loading
            SessionStatus.NetworkError -> SupabaseSession.NetworkError
            is SessionStatus.NotAuthenticated -> SupabaseSession.Unauthenticated
            else -> SupabaseSession.Unauthenticated
        }
    }

internal fun UserInfo.toSupabaseUser(): SupabaseUser = SupabaseUser(
    id = id,
    email = email,
    username = (userMetadata?.get("username") as? JsonPrimitive)?.contentOrNull,
    // Phone signups confirm phone_confirmed_at instead of email; either one
    // means the account identity is verified (field name kept for callers).
    isEmailVerified = emailConfirmedAt != null || phoneConfirmedAt != null
)
