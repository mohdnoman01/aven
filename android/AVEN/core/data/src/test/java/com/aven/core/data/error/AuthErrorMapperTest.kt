package com.aven.core.data.error

import com.aven.core.common.result.AppError
import com.aven.core.network.supabase.SupabaseAuthException
import com.aven.core.network.supabase.SupabaseNetworkException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthErrorMapperTest {

    @Test
    fun `network failures become network errors`() {
        val error = SupabaseNetworkException("down").toAppError()

        assertTrue(error is AppError.NetworkError)
    }

    @Test
    fun `invalid credentials map to a friendly auth error`() {
        val error = SupabaseAuthException(
            serverMessage = "Invalid login credentials",
            message = "Invalid login credentials"
        ).toAppError()

        assertEquals("Incorrect email or password.", error.message)
    }

    @Test
    fun `duplicate username trigger error maps to username taken`() {
        val error = SupabaseAuthException(
            serverMessage = "username_taken",
            message = "Database error saving new user"
        ).toAppError()

        assertEquals("That username is taken. Try another one.", error.message)
    }

    @Test
    fun `invalid username trigger error maps to the username rule`() {
        val error = SupabaseAuthException(
            serverMessage = "invalid_username",
            message = "Database error saving new user"
        ).toAppError()

        assertEquals(
            "Use 3-24 lowercase letters, numbers or underscores.",
            error.message
        )
    }

    @Test
    fun `expired otp maps to invalid code`() {
        val error = SupabaseAuthException(
            serverMessage = "Token has expired or is invalid",
            message = "Token has expired or is invalid"
        ).toAppError()

        assertEquals("That code is invalid or expired. Request a new one.", error.message)
    }
}
