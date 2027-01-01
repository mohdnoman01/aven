package com.aven.core.network.supabase

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.exceptions.HttpRequestException
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.gotrue.OtpType
import io.github.jan.supabase.gotrue.auth
import io.github.jan.supabase.gotrue.providers.builtin.Email
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

class SupabaseAuthDataSource @Inject constructor(
    private val supabaseClient: SupabaseClient
) {
    val session: Flow<SupabaseSession> = supabaseClient.authSessionFlow()

    suspend fun signIn(email: String, password: String): SupabaseUser = withOpLog("auth.sign_in") {
        // One bounded retry ONLY on transient transport failures (flaky
        // mobile networks timed out "Could not reach the server" here).
        // Wrong-password errors are SupabaseAuthException and never retried.
        retryTransientReads(maxAttempts = 2, baseDelayMs = 800, maxDelayMs = 1500) {
            authCall {
                supabaseClient.auth.signInWith(Email) {
                    this.email = email
                    this.password = password
                }
                currentUser()
            }
        }
    }

    /**
     * Resolves a login identifier to the email Supabase Auth expects.
     * Emails pass through; usernames go through the resolve_login_email RPC
     * (SECURITY DEFINER, joins profiles -> auth.users). Returns null when
     * the username does not exist.
     */
    suspend fun resolveLoginEmail(identifier: String): String? {
        val value = identifier.trim()
        if (value.contains('@')) return value
        return authCall {
            val json = supabaseClient.postgrest.rpc(
                function = "resolve_login_email",
                parameters = buildJsonObject {
                    put("p_identifier", value.lowercase())
                }
            ).decodeAs<JsonElement>()
            (json as? JsonPrimitive)?.contentOrNull
        }
    }

    suspend fun signUp(email: String, password: String, username: String): SupabaseUser = authCall {
        val result = supabaseClient.auth.signUpWith(Email) {
            this.email = email
            this.password = password
            data = buildJsonObject {
                put("username", username)
                put("display_name", username)
            }
        }
        if (result != null) {
            SupabaseUser(
                id = result.id,
                email = result.email,
                username = username,
                isEmailVerified = false
            )
        } else {
            currentUser()
        }
    }

    suspend fun verifyEmailOtp(email: String, token: String): SupabaseUser = authCall {
        // SDK suggests EMAIL, but that is passwordless OTP; email confirmation is SIGNUP.
        supabaseClient.auth.verifyEmailOtp(OtpType.Email.SIGNUP, email, token)
        currentUser()
    }

    suspend fun resendVerificationEmail(email: String): Unit = authCall {
        supabaseClient.auth.resendEmail(OtpType.Email.SIGNUP, email)
    }

    suspend fun requestPasswordReset(email: String): Unit = authCall {
        supabaseClient.auth.resetPasswordForEmail(email)
    }

    suspend fun resetPassword(email: String, token: String, newPassword: String): Unit = authCall {
        var recoverySessionCreated = false
        try {
            supabaseClient.auth.verifyEmailOtp(OtpType.Email.RECOVERY, email, token)
            recoverySessionCreated = true
            supabaseClient.auth.modifyUser { password = newPassword }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (recoverySessionCreated) {
                runCatching { supabaseClient.auth.clearSession() }
            }
            throw e
        }
        signOut()
    }

    suspend fun deleteAccount(): Unit = authCall {
        supabaseClient.postgrest.rpc(
            function = "delete_my_account",
            parameters = buildJsonObject {}
        )
        Unit
    }

    suspend fun signOut(): Unit = authCall {
        try {
            supabaseClient.auth.signOut()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // A failed network sign-out must not leave the local session usable.
            supabaseClient.auth.clearSession()
        }
    }

    suspend fun restoreSession(): Unit = withOpLog("auth.restore") {
        authCall {
            if (!supabaseClient.auth.loadFromStorage()) {
                supabaseClient.auth.clearSession()
            }
        }
    }

    suspend fun isUsernameAvailable(username: String): Boolean = authCall {
        supabaseClient.postgrest.rpc(
            function = "is_username_available",
            parameters = buildJsonObject {
                put("requested_username", username)
            }
        ).decodeAs<Boolean>()
    }

    private suspend fun currentUser(): SupabaseUser {
        val user = supabaseClient.auth.currentUserOrNull()
            ?: supabaseClient.auth.retrieveUserForCurrentSession(updateSession = true)
        return user.toSupabaseUser()
    }

    private suspend fun <T> authCall(block: suspend () -> T): T = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: RestException) {
        throw SupabaseAuthException(
            serverMessage = e.error,
            message = e.description ?: e.message ?: "Authentication failed",
            cause = e
        )
    } catch (e: HttpRequestException) {
        throw SupabaseNetworkException("Could not reach the server.", e)
    } catch (e: IOException) {
        throw SupabaseNetworkException("Could not reach the server.", e)
    }
}
