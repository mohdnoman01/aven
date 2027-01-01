package com.aven.core.data.repository

import com.aven.core.common.result.AppError
import com.aven.core.common.result.Resource
import com.aven.core.data.error.toAppError
import com.aven.core.data.mapper.toDomain
import com.aven.core.domain.model.AuthState
import com.aven.core.domain.repository.AuthRepository
import com.aven.core.model.User
import com.aven.core.network.supabase.SupabaseAuthDataSource
import com.aven.core.network.supabase.SupabaseStorageDataSource
import com.aven.core.network.supabase.SupabaseAuthException
import com.aven.core.network.supabase.SupabaseSession
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class AuthRepositoryImpl @Inject constructor(
    private val dataSource: SupabaseAuthDataSource,
    private val storageDataSource: SupabaseStorageDataSource
) : AuthRepository {

    override val authState: Flow<AuthState> = dataSource.session.map { session ->
        when (session) {
            SupabaseSession.Loading -> AuthState.Loading
            is SupabaseSession.Authenticated -> session.user.toDomain().let { user ->
                if (session.user.isEmailVerified) {
                    AuthState.Authenticated(user)
                } else {
                    AuthState.Unverified(user)
                }
            }
            SupabaseSession.Unauthenticated -> AuthState.Unauthenticated
            SupabaseSession.NetworkError -> AuthState.NetworkError
        }
    }

    override suspend fun login(identifier: String, pass: String): Resource<User> {
        // Phone identifiers arrive normalized to E.164 from LoginUseCase and
        // sign in with phone+password directly (no email resolution).
        if (identifier.startsWith("+")) {
            return call { dataSource.signInWithPhone(identifier, pass).toDomain() }
        }
        val email = try {
            dataSource.resolveLoginEmail(identifier)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return Resource.Error(e.toAppError())
        }
        if (email.isNullOrBlank()) {
            // Generic message: never reveal whether the identifier exists.
            return Resource.Error(
                AppError.ValidationError("Incorrect email, username, or password.")
            )
        }
        return call { dataSource.signIn(email, pass).toDomain() }
    }

    override suspend fun signUp(
        email: String,
        pass: String,
        username: String
    ): Resource<User> {
        usernameUnavailableError(username)?.let { return Resource.Error(it) }
        return call { dataSource.signUp(email, pass, username).toDomain() }
    }

    override suspend fun signUpWithPhone(
        phone: String,
        pass: String,
        username: String
    ): Resource<Unit> {
        usernameUnavailableError(username)?.let { return Resource.Error(it) }
        return call { dataSource.signUpWithPhone(phone, pass, username) }
    }

    override suspend fun verifyEmailOtp(email: String, code: String): Resource<User> = call {
        dataSource.verifyEmailOtp(email, code).toDomain()
    }

    override suspend fun resendVerificationEmail(email: String): Resource<Unit> = call {
        dataSource.resendVerificationEmail(email)
    }

    override suspend fun requestPasswordReset(email: String): Resource<Unit> = call {
        dataSource.requestPasswordReset(email)
    }

    override suspend fun resetPassword(
        email: String,
        code: String,
        newPassword: String
    ): Resource<Unit> = call {
        dataSource.resetPassword(email, code, newPassword)
    }

    override suspend fun verifyPhoneOtp(phone: String, code: String): Resource<User> = call {
        dataSource.verifyPhoneOtp(phone, code).toDomain()
    }

    override suspend fun resendPhoneOtp(phone: String): Resource<Unit> = call {
        dataSource.resendPhoneOtp(phone)
    }

    override suspend fun requestPhonePasswordReset(phone: String): Resource<Unit> = call {
        dataSource.requestPhoneOtp(phone)
    }

    override suspend fun resetPhonePassword(
        phone: String,
        code: String,
        newPassword: String
    ): Resource<Unit> = call {
        dataSource.resetPhonePassword(phone, code, newPassword)
    }

    override suspend fun logout(): Resource<Unit> = call {
        dataSource.signOut()
    }

    override suspend fun deleteAccount(): Resource<Unit> = call {
        // Best-effort storage cleanup first; never block deletion on it.
        runCatching { storageDataSource.deleteOwnObjectsBestEffort() }
        dataSource.deleteAccount()
        // The auth user no longer exists; signOut falls back to clearing the
        // locally stored session when the server call cannot complete.
        dataSource.signOut()
    }

    override suspend fun retrySessionRestore(): Resource<Unit> = call {
        dataSource.restoreSession()
    }

    override fun getCurrentUser(): Flow<User?> = authState.map { state ->
        (state as? AuthState.Authenticated)?.user
    }

    /**
     * Returns the error to show when [username] cannot be used, or null when
     * it can. A schema-cache miss (RPC not deployed yet) counts as usable;
     * the signup trigger still enforces uniqueness.
     */
    private suspend fun usernameUnavailableError(username: String): AppError? {
        val available = try {
            dataSource.isUsernameAvailable(username)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e.isMissingUsernameRpc()) {
                true
            } else {
                return e.toAppError()
            }
        }
        return if (available) null else AppError.ValidationError("That username is taken.")
    }

    // Preflight is optional: a schema-cache miss means the RPC is not deployed yet; the signup trigger still enforces uniqueness.
    private fun Throwable.isMissingUsernameRpc(): Boolean =
        "${(this as? SupabaseAuthException)?.serverMessage.orEmpty()} $message ${cause?.message}"
            .lowercase()
            .let { "pgrst202" in it || "schema cache" in it || "could not find the function" in it }

    private suspend fun <T> call(block: suspend () -> T): Resource<T> = try {
        Resource.Success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Resource.Error(e.toAppError())
    }
}
