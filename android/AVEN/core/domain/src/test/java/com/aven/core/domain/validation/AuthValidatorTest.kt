package com.aven.core.domain.validation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AuthValidatorTest {

    @Test
    fun `email accepts a valid address and trims whitespace`() {
        assertNull(AuthValidator.emailError("  person@example.com  "))
    }

    @Test
    fun `email rejects blank and malformed addresses`() {
        assertEquals("Email is required.", AuthValidator.emailError(""))
        assertEquals(
            "Enter a valid email address.",
            AuthValidator.emailError("not-an-email")
        )
    }

    @Test
    fun `password requires eight characters`() {
        assertEquals(
            "Password must be at least 8 characters.",
            AuthValidator.passwordError("short")
        )
        assertNull(AuthValidator.passwordError("longenough"))
    }

    @Test
    fun `username requires lowercase letters numbers or underscores`() {
        assertEquals(
            "Use 3-24 lowercase letters, numbers or underscores.",
            AuthValidator.usernameError("Bad Name")
        )
        assertEquals(
            "Use 3-24 lowercase letters, numbers or underscores.",
            AuthValidator.usernameError("ab")
        )
        assertNull(AuthValidator.usernameError("aven_user_1"))
    }

    @Test
    fun `identifier accepts email or lowercase-normalizable username`() {
        assertEquals(
            "Email, username, or phone is required.",
            AuthValidator.identifierError("  ")
        )
        assertNull(AuthValidator.identifierError("person@example.com"))
        assertEquals(
            "Enter a valid email address.",
            AuthValidator.identifierError("person@nodot")
        )
        assertNull(AuthValidator.identifierError("Dev_Nomii"))
        assertEquals(
            "Use 3-24 lowercase letters, numbers or underscores.",
            AuthValidator.identifierError("bad name")
        )
    }

    @Test
    fun `phone normalizes Indian numbers to E164`() {
        assertEquals("+919876543210", AuthValidator.normalizePhone("9876543210"))
        assertEquals("+919876543210", AuthValidator.normalizePhone("+91 98765 43210"))
        assertEquals("+919876543210", AuthValidator.normalizePhone("09876543210"))
        assertEquals("+919876543210", AuthValidator.normalizePhone("919876543210"))
        assertEquals("+12025550123", AuthValidator.normalizePhone("+12025550123"))
    }

    @Test
    fun `phone rejects implausible numbers`() {
        assertEquals(null, AuthValidator.normalizePhone(""))
        assertEquals(null, AuthValidator.normalizePhone("12345"))
        assertEquals(
            "Enter a valid phone number with country code (for example +91 98765 43210).",
            AuthValidator.phoneError("12345")
        )
        assertNull(AuthValidator.phoneError("9876543210"))
    }

    @Test
    fun `identifier treats ten digit Indian number as phone`() {
        assertNull(AuthValidator.identifierError("9876543210"))
        assertNull(AuthValidator.identifierError("dev_nomii"))
        assertEquals(
            "Use 3-24 lowercase letters, numbers or underscores.",
            AuthValidator.identifierError("ab")
        )
    }

    @Test
    fun `otp requires exactly six digits`() {
        assertEquals("Enter the 6-digit code.", AuthValidator.otpError("12345"))
        assertEquals("Enter the 6-digit code.", AuthValidator.otpError("abcdef"))
        assertNull(AuthValidator.otpError(" 123456 "))
    }
}
