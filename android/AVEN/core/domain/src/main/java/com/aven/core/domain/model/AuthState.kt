package com.aven.core.domain.model

import com.aven.core.model.User

sealed interface AuthState {
    data object Loading : AuthState
    data class Authenticated(val user: User) : AuthState
    data class Unverified(val user: User) : AuthState
    data object Unauthenticated : AuthState
    data object NetworkError : AuthState
}
