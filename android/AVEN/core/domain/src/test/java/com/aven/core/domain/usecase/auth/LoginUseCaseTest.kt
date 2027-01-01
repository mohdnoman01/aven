package com.aven.core.domain.usecase.auth

import com.aven.core.common.result.AppError
import com.aven.core.common.result.Resource
import com.aven.core.domain.model.AuthState
import com.aven.core.domain.repository.AuthRepository
import com.aven.core.model.User
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LoginUseCaseTest {

    private class FakeAuthRepository : AuthRepository {
        var loginIdentifier: String? = null
        var loginCalls = 0

        override val authState: Flow<AuthState> = MutableStateFlow(AuthState.Unauthenticated)

        override suspend fun login(identifier: String, pass: String): Resource<User> {
            loginCalls++
            loginIdentifier = identifier
            return Resource.Success(
                User(id = "1", username = "dev_nomii", email = "dev@example.com")
            )
        }

        override suspend fun signUp(email: String, pass: String, username: String): Resource<User> =
            Resource.Success(User(id = "1", username = username, email = email))

        override suspend fun verifyEmailOtp(email: String, code: String): Resource<User> =
            Resource.Success(User(id = "1", username = "dev_nomii", email = email))

        override suspend fun resendVerificationEmail(email: String): Resource<Unit> =
            Resource.Success(Unit)

        override suspend fun requestPasswordReset(email: String): Resource<Unit> =
            Resource.Success(Unit)

        override suspend fun resetPassword(email: String, code: String, newPassword: String): Resource<Unit> =
            Resource.Success(Unit)

        override suspend fun signUpWithPhone(phone: String, pass: String, username: String): Resource<Unit> =
            Resource.Success(Unit)

        override suspend fun verifyPhoneOtp(phone: String, code: String): Resource<User> =
            Resource.Success(User(id = "1", username = "dev_nomii", email = ""))

        override suspend fun resendPhoneOtp(phone: String): Resource<Unit> =
            Resource.Success(Unit)

        override suspend fun requestPhonePasswordReset(phone: String): Resource<Unit> =
            Resource.Success(Unit)

        override suspend fun resetPhonePassword(phone: String, code: String, newPassword: String): Resource<Unit> =
            Resource.Success(Unit)

        override suspend fun logout(): Resource<Unit> = Resource.Success(Unit)
        override suspend fun deleteAccount(): Resource<Unit> = Resource.Success(Unit)
        override suspend fun retrySessionRestore(): Resource<Unit> = Resource.Success(Unit)
        override fun getCurrentUser(): Flow<User?> = MutableStateFlow(null)
    }

    @Test
    fun `username is lowercased before login`() = runBlocking {
        val repo = FakeAuthRepository()
        val result = LoginUseCase(repo)("Dev_Nomii", "password123")
        assertTrue(result is Resource.Success)
        assertEquals("dev_nomii", repo.loginIdentifier)
    }

    @Test
    fun `email is trimmed and passed through`() = runBlocking {
        val repo = FakeAuthRepository()
        val result = LoginUseCase(repo)("  dev@example.com ", "password123")
        assertTrue(result is Resource.Success)
        assertEquals("dev@example.com", repo.loginIdentifier)
    }

    @Test
    fun `bare Indian phone number is normalized to E164`() = runBlocking {
        val repo = FakeAuthRepository()
        val result = LoginUseCase(repo)("9876543210", "password123")
        assertTrue(result is Resource.Success)
        assertEquals("+919876543210", repo.loginIdentifier)
    }

    @Test
    fun `invalid identifier never reaches repository`() = runBlocking {
        val repo = FakeAuthRepository()
        val result = LoginUseCase(repo)("bad name", "password123")
        assertTrue(result is Resource.Error)
        assertEquals(0, repo.loginCalls)
        assertTrue(
            (result as Resource.Error).error is AppError.ValidationError
        )
    }
}
