package com.aven.core.common.result

sealed class AppError(override val message: String) : Exception(message) {
    data class NetworkError(val code: Int = 0, override val message: String = "Network connection failed") : AppError(message)
    data class AuthError(override val message: String = "Authentication failed") : AppError(message)
    data class ValidationError(override val message: String = "Validation failed") : AppError(message)
    data class UnknownError(override val message: String = "An unexpected error occurred") : AppError(message)
}
