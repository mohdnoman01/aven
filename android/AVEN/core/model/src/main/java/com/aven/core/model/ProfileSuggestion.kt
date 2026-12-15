package com.aven.core.model

data class ProfileSuggestion(
    val id: String,
    val username: String,
    val bio: String?,
    val sharedInterestCount: Int,
    val avatarUrl: String? = null
)
