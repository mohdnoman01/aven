package com.aven.core.data.error

import com.aven.core.common.result.AppError
import com.aven.core.network.supabase.SupabaseAuthException
import com.aven.core.network.supabase.SupabaseNetworkException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    fun `missing rpc maps to a temporary signup error`() {
        val error = SupabaseAuthException(
            serverMessage = "PGRST202",
            message = "Could not find the function in the schema cache"
        ).toAppError()

        assertEquals("Signup is temporarily unavailable. Please try again later.", error.message)
    }

    @Test
    fun `email send rate limit maps to too many attempts`() {
        val error = SupabaseAuthException(
            serverMessage = "over_email_send_rate_limit",
            message = "Email rate limit exceeded"
        ).toAppError()

        assertEquals("Too many attempts. Please wait and try again.", error.message)
    }

    @Test
    fun `expired otp maps to invalid code`() {
        val error = SupabaseAuthException(
            serverMessage = "Token has expired or is invalid",
            message = "Token has expired or is invalid"
        ).toAppError()

        assertEquals("That code is invalid or expired. Request a new one.", error.message)
    }

    @Test
    fun `unconfirmed email maps to a verification prompt`() {
        val error = SupabaseAuthException(
            serverMessage = "Email not confirmed",
            message = "Email not confirmed"
        ).toAppError()

        assertEquals("Please verify your email before signing in.", error.message)
    }

    @Test
    fun `already registered email maps to an account exists message`() {
        val error = SupabaseAuthException(
            serverMessage = "User already registered",
            message = "User already registered"
        ).toAppError()

        assertEquals("An account with this email already exists.", error.message)
    }

    @Test
    fun `identifiable username unique violation maps to username taken`() {
        val error = SupabaseAuthException(
            serverMessage = "duplicate key value violates unique constraint \"profiles_username_unique\"",
            message = "Database error saving new user"
        ).toAppError()

        assertEquals("That username is taken. Try another one.", error.message)
    }

    @Test
    fun `generic database errors are not mislabeled as username conflicts`() {
        val error = SupabaseAuthException(
            serverMessage = "Database error saving new user",
            message = "Database error saving new user"
        ).toAppError()

        assertEquals("Something went wrong on our side. Please try again.", error.message)
    }

    @Test
    fun `non username unique violations map to a generic database error`() {
        val error = SupabaseAuthException(
            serverMessage = "duplicate key value violates unique constraint \"profiles_pkey\"",
            message = "Database error saving new user"
        ).toAppError()

        assertEquals("Something went wrong on our side. Please try again.", error.message)
    }

    @Test
    fun `confirmation email failures map to a generic database error`() {
        val error = SupabaseAuthException(
            serverMessage = "Error sending confirmation email",
            message = "Error sending confirmation email"
        ).toAppError()

        assertEquals("Something went wrong on our side. Please try again.", error.message)
    }

    @Test
    fun `weak password maps to the password rule`() {
        val error = SupabaseAuthException(
            serverMessage = "Password should be at least 8 characters",
            message = "Password should be at least 8 characters"
        ).toAppError()

        assertEquals("Use a password with at least 8 characters.", error.message)
    }

    @Test
    fun `disabled signups map to the signup disabled message`() {
        val error = SupabaseAuthException(
            serverMessage = "Signups not allowed for this instance",
            message = "Signups not allowed for this instance"
        ).toAppError()

        assertEquals("New signups are currently disabled.", error.message)
    }

    @Test
    fun `invalid email maps to the email prompt`() {
        val error = SupabaseAuthException(
            serverMessage = "Email address is invalid",
            message = "Email address is invalid"
        ).toAppError()

        assertEquals("Enter a valid email address.", error.message)
    }

    @Test
    fun `friendship requirement maps to an add friend prompt`() {
        val error = SupabaseAuthException(
            serverMessage = "friendship_required",
            message = "friendship_required"
        ).toAppError()

        assertEquals("Add them as a friend first.", error.message)
    }

    @Test
    fun `duplicate friend request maps to a friendly message`() {
        val error = SupabaseAuthException(
            serverMessage = "duplicate key value violates unique constraint \"friendships_pair_unique\"",
            message = "Database error"
        ).toAppError()

        assertEquals("Friend request already exists.", error.message)
    }

    @Test
    fun `missing dm rpc maps to a temporary dm message`() {
        val error = SupabaseAuthException(
            serverMessage = "PGRST202",
            message = "Could not find the function public.create_or_get_direct_room(other_user)"
        ).toAppError()

        assertEquals("Direct messages are temporarily unavailable. Please try again later.", error.message)
    }

    @Test
    fun `invalid community maps to an interest prompt`() {
        val error = SupabaseAuthException(
            serverMessage = "invalid_community",
            message = "invalid_community"
        ).toAppError()

        assertEquals("Choose a valid interest for this room.", error.message)
    }

    @Test
    fun `missing room rpc maps to a temporary rooms message`() {
        val error = SupabaseAuthException(
            serverMessage = "PGRST202",
            message = "Could not find the function public.create_room(p_name, p_community_id, p_room_type)"
        ).toAppError()

        assertEquals("Rooms are temporarily unavailable. Please try again later.", error.message)
    }

    @Test
    fun `unknown throwables never surface raw text`() {
        val payloads = listOf(
            "Request failed Authorization: Bearer eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIn0.signaturepart",
            "Headers: [apikey=[sb_publishable_example], Authorization=[Bearer eyJhbGciOiJIUzI1NiJ9.x]]",
            "GET https://proj.supabase.co/storage/v1/object/x.jpg?token=abc123&signature=deadbeef failed",
            "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiIxIn0.dozensign",
            "x".repeat(500),
            "boom"
        )

        payloads.forEach { payload ->
            val error = RuntimeException(payload).toAppError()

            assertEquals("An unexpected error occurred.", error.message)
            assertFalse(error.message.contains("Bearer"))
            assertFalse(error.message.contains("eyJ"))
            assertFalse(error.message.contains("token="))
            assertFalse(error.message.contains("signature"))
            assertFalse(error.message.contains("apikey"))
        }
    }

    @Test
    fun `auth errors with credential material in server text map to fixed friendly text`() {
        val error = SupabaseAuthException(
            serverMessage = "Invalid login credentials Bearer eyJhbGciOiJIUzI1NiJ9.leaked",
            message = "Invalid login credentials"
        ).toAppError()

        assertEquals("Incorrect email or password.", error.message)
        assertFalse(error.message.contains("eyJ"))
        assertFalse(error.message.contains("Bearer"))
    }

    @Test
    fun `unknown errors map to the generic fallback`() {
        val error = SupabaseAuthException(
            serverMessage = "Something unexpected",
            message = "Something unexpected"
        ).toAppError()

        assertEquals("Something went wrong. Please try again.", error.message)
    }
}
