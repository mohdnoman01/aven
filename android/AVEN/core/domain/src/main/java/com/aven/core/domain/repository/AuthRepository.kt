package com.aven.core.domain.repository

import com.aven.core.common.result.Resource
import com.aven.core.domain.model.AuthState
import com.aven.core.model.User
import kotlinx.coroutines.flow.Flow

interface AuthRepository {
    val authState: Flow<AuthState>

    /** Accepts an email, a username, or (later) a phone number as identifier. */
    suspend fun login(identifier: String, pass: String): Resource<User>
    suspend fun signUp(email: String, pass: String, username: String): Resource<User>
    suspend fun verifyEmailOtp(email: String, code: String): Resource<User>
    suspend fun resendVerificationEmail(email: String): Resource<Unit>
    suspend fun requestPasswordReset(email: String): Resource<Unit>
    suspend fun resetPassword(email: String, code: String, newPassword: String): Resource<Unit>
    suspend fun signUpWithPhone(phone: String, pass: String, username: String): Resource<Unit>
    suspend fun verifyPhoneOtp(phone: String, code: String): Resource<User>
    suspend fun resendPhoneOtp(phone: String): Resource<Unit>
    suspend fun requestPhonePasswordReset(phone: String): Resource<Unit>
    suspend fun resetPhonePassword(phone: String, code: String, newPassword: String): Resource<Unit>
    suspend fun logout(): Resource<Unit>
    suspend fun deleteAccount(): Resource<Unit>
    suspend fun retrySessionRestore(): Resource<Unit>
    fun getCurrentUser(): Flow<User?>
}
