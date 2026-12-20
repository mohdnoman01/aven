package com.aven.core.model

data class BlockedUser(
    val id: String,
    val username: String,
    val displayName: String,
    val avatarUrl: String? = null
)
