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
            value.isBlank() -> "Email, username, or phone is required."
            value.contains('@') -> emailError(value)
            normalizePhone(value) != null -> phoneError(value)
            else -> usernameError(value.lowercase())
        }
    }

    private val e164Pattern = Regex("^\\+[1-9]\\d{7,14}$")

    /**
     * Normalizes a typed phone number to E.164 ("+91..."), or null when it
     * is not a plausible phone. Bare 10-digit Indian numbers (starting 6-9)
     * get +91; trunk-0 and 91-prefixed forms are folded the same way.
     */
    fun normalizePhone(raw: String): String? {
        val cleaned = raw.trim().replace(Regex("[\\s\\-()]"), "")
        if (cleaned.isEmpty()) return null
        val candidate = when {
            cleaned.startsWith("+") -> cleaned
            cleaned.length == 10 && cleaned.all(Char::isDigit) && cleaned[0] in '6'..'9' ->
                "+91$cleaned"
            cleaned.length == 11 && cleaned.startsWith("0") && cleaned.all(Char::isDigit) ->
                "+91" + cleaned.drop(1)
            cleaned.length == 12 && cleaned.startsWith("91") && cleaned.all(Char::isDigit) ->
                "+$cleaned"
            else -> cleaned
        }
        return candidate.takeIf { e164Pattern.matches(it) }
    }

    fun phoneError(raw: String): String? = when {
        raw.isBlank() -> "Phone number is required."
        normalizePhone(raw) == null ->
            "Enter a valid phone number with country code (for example +91 98765 43210)."
        else -> null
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
