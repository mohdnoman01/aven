package com.aven.core.data.repository

import com.aven.core.common.result.AppError
import com.aven.core.common.result.Resource
import com.aven.core.domain.model.AuthState
import com.aven.core.network.supabase.SupabaseAuthDataSource
import com.aven.core.network.supabase.SupabaseStorageDataSource
import com.aven.core.network.supabase.SupabaseAuthException
import com.aven.core.network.supabase.SupabaseSession
import com.aven.core.network.supabase.SupabaseUser
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AuthRepositoryImplTest {

    private val dataSource = mockk<SupabaseAuthDataSource>()
    private val storageDataSource = mockk<SupabaseStorageDataSource>()
    private val repository by lazy { AuthRepositoryImpl(dataSource, storageDataSource) }

    @Before
    fun setUp() {
        every { dataSource.session } returns emptyFlow()
    }

    private val user = SupabaseUser(
        id = "user-id",
        email = "person@example.com",
        username = "aven_user",
        isEmailVerified = true
    )

    @Test
    fun `auth state maps an authenticated session to a domain user`() = runTest {
        every { dataSource.session } returns flowOf(SupabaseSession.Authenticated(user))

        val state = repository.authState.first()

        assertEquals(
            AuthState.Authenticated(
                com.aven.core.model.User(
                    id = "user-id",
                    username = "aven_user",
                    email = "person@example.com"
                )
            ),
            state
        )
    }

    @Test
    fun `an unconfirmed session maps to the unverified state`() = runTest {
        every {
            dataSource.session
        } returns flowOf(SupabaseSession.Authenticated(user.copy(isEmailVerified = false)))

        val state = repository.authState.first()

        assertEquals(
            AuthState.Unverified(
                com.aven.core.model.User(
                    id = "user-id",
                    username = "aven_user",
                    email = "person@example.com"
                )
            ),
            state
        )
    }

    @Test
    fun `session restore retry delegates to the data source`() = runTest {
        coEvery { dataSource.restoreSession() } returns Unit

        val result = repository.retrySessionRestore()

        assertTrue(result is Resource.Success)
        coVerify(exactly = 1) { dataSource.restoreSession() }
    }

    @Test
    fun `login returns success with the mapped user`() = runTest {
        coEvery { dataSource.resolveLoginEmail("person@example.com") } returns "person@example.com"
        coEvery { dataSource.signIn("person@example.com", "password123") } returns user

        val result = repository.login("person@example.com", "password123")

        assertTrue(result is Resource.Success)
        assertEquals("aven_user", (result as Resource.Success).data.username)
    }

    @Test
    fun `username login resolves the email before signing in`() = runTest {
        coEvery { dataSource.resolveLoginEmail("aven_user") } returns "person@example.com"
        coEvery { dataSource.signIn("person@example.com", "password123") } returns user

        val result = repository.login("aven_user", "password123")

        assertTrue(result is Resource.Success)
    }

    @Test
    fun `unknown username fails generically without a sign-in attempt`() = runTest {
        coEvery { dataSource.resolveLoginEmail("ghost_user") } returns null

        val result = repository.login("ghost_user", "password123")

        assertTrue(result is Resource.Error)
        assertEquals(
            "Incorrect email, username, or password.",
            (result as Resource.Error).error.message
        )
        coVerify(exactly = 0) { dataSource.signIn(any(), any()) }
    }

    @Test
    fun `sign up stops before creating the user when the username is taken`() = runTest {
        coEvery { dataSource.isUsernameAvailable("aven_user") } returns false

        val result = repository.signUp("person@example.com", "password123", "aven_user")

        assertTrue(result is Resource.Error)
        assertTrue((result as Resource.Error).error is AppError.ValidationError)
        assertEquals("That username is taken.", result.error.message)
        coVerify(exactly = 0) { dataSource.signUp(any(), any(), any()) }
    }

    @Test
    fun `phone login signs in with the phone provider directly`() = runTest {
        coEvery { dataSource.signInWithPhone("+919876543210", "password123") } returns user

        val result = repository.login("+919876543210", "password123")

        assertTrue(result is Resource.Success)
        coVerify(exactly = 0) { dataSource.resolveLoginEmail(any()) }
    }

    @Test
    fun `phone sign up stops when the username is taken`() = runTest {
        coEvery { dataSource.isUsernameAvailable("aven_user") } returns false

        val result = repository.signUpWithPhone("+919876543210", "password123", "aven_user")

        assertTrue(result is Resource.Error)
        assertEquals("That username is taken.", (result as Resource.Error).error.message)
        coVerify(exactly = 0) { dataSource.signUpWithPhone(any(), any(), any()) }
    }

    @Test
    fun `auth errors are mapped to friendly messages`() = runTest {
        coEvery { dataSource.resolveLoginEmail("person@example.com") } returns "person@example.com"
        coEvery { dataSource.signIn(any(), any()) } throws SupabaseAuthException(
            serverMessage = "Invalid login credentials",
            message = "Invalid login credentials"
        )

        val result = repository.login("person@example.com", "password123")

        assertTrue(result is Resource.Error)
        assertEquals("Incorrect email or password.", (result as Resource.Error).error.message)
    }

    @Test
    fun `sign up continues when the username RPC is missing from the schema cache`() = runTest {
        coEvery { dataSource.isUsernameAvailable("aven_user") } throws SupabaseAuthException(
            serverMessage = "PGRST202",
            message = "Could not find the function public.is_username_available(requested_username) in the schema cache"
        )
        coEvery {
            dataSource.signUp("person@example.com", "password123", "aven_user")
        } returns user

        val result = repository.signUp("person@example.com", "password123", "aven_user")

        assertTrue(result is Resource.Success)
    }

    @Test
    fun `sign up creates the user when the username is available`() = runTest {
        coEvery { dataSource.isUsernameAvailable("aven_user") } returns true
        coEvery {
            dataSource.signUp("person@example.com", "password123", "aven_user")
        } returns user

        val result = repository.signUp("person@example.com", "password123", "aven_user")

        assertTrue(result is Resource.Success)
        assertEquals("aven_user", (result as Resource.Success).data.username)
    }

    @Test
    fun `sign up stops when the username check fails for another reason`() = runTest {
        coEvery { dataSource.isUsernameAvailable("aven_user") } throws SupabaseAuthException(
            serverMessage = "Network unreachable",
            message = "Network unreachable"
        )

        val result = repository.signUp("person@example.com", "password123", "aven_user")

        assertTrue(result is Resource.Error)
        coVerify(exactly = 0) { dataSource.signUp(any(), any(), any()) }
    }
}
