package com.aven.core.domain.validation

object AuthValidator {
    const val MIN_PASSWORD_LENGTH = 8

    private val emailPattern = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    private val usernamePattern = Regex("^[a-z0-9_]{3,24}$")
    private val otpPattern = Regex("^\\d{6}$")

    fun emailError(email: String): String? = when {
        email.isBlank() -> "Email is required."
        !emailPattern.matches(email.trim()) -> "Enter a valid email address."
        else -> null
    }

    fun identifierError(identifier: String): String? {
        val value = identifier.trim()
        return when {
            value.isBlank() -> "Email or username is required."
            value.contains('@') -> emailError(value)
            else -> usernameError(value.lowercase())
        }
    }

    fun passwordError(password: String): String? = when {
        password.length < MIN_PASSWORD_LENGTH ->
            "Password must be at least $MIN_PASSWORD_LENGTH characters."
        else -> null
    }

    fun usernameError(username: String): String? = when {
        username.isBlank() -> "Username is required."
        !usernamePattern.matches(username) ->
            "Use 3-24 lowercase letters, numbers or underscores."
        else -> null
    }

    fun otpError(code: String): String? = when {
        !otpPattern.matches(code.trim()) -> "Enter the 6-digit code."
        else -> null
    }
}
