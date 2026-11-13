package com.aven.core.model

data class User(
    val id: String,
    val username: String,
    val email: String,
    val avatarUrl: String? = null,
    val isOnline: Boolean = false
)
