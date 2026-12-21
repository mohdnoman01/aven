package com.aven.core.model

data class User(
    val id: String,
    val username: String,
    val email: String,
    val bio: String? = null,
    val avatarUrl: String? = null,
    val isPrivate: Boolean = false,
    val showSeen: Boolean = true,
    val isOnline: Boolean = false
)
