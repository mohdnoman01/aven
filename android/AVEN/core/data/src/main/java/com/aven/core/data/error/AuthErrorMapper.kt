package com.aven.core.data.error

import com.aven.core.common.result.AppError
import com.aven.core.network.supabase.SupabaseAuthException
import com.aven.core.network.supabase.SupabaseNetworkException

fun Throwable.toAppError(): AppError = when (this) {
    is SupabaseNetworkException -> AppError.NetworkError(
        message = "Could not reach the server. Check your connection and try again."
    )
    is SupabaseAuthException -> AppError.AuthError(authMessage(serverMessage ?: message))
    else -> AppError.UnknownError(message ?: "An unexpected error occurred.")
}

private fun authMessage(raw: String?): String {
    val message = raw.orEmpty().lowercase()
    return when {
        "invalid login credentials" in message -> "Incorrect email or password."
        "email not confirmed" in message -> "Please verify your email before signing in."
        "user already registered" in message || "already registered" in message ->
            "An account with this email already exists."
        "username_taken" in message || "database error saving new user" in message ->
            "That username is taken. Try another one."
        "invalid_username" in message ->
            "Use 3-24 lowercase letters, numbers or underscores."
        "password should be at least" in message || "weak password" in message ->
            "Use a password with at least 8 characters."
        "only request this after" in message || "rate limit" in message ->
            "Too many attempts. Please wait and try again."
        "token has expired" in message || "invalid otp" in message ->
            "That code is invalid or expired. Request a new one."
        "signups not allowed" in message -> "New signups are currently disabled."
        "email address is invalid" in message || "unable to validate email" in message ->
            "Enter a valid email address."
        else -> "Something went wrong. Please try again."
    }
}
