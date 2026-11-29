package com.aven.core.model

data class UserProfile(
    val user: User,
    val bio: String = "",
    val interests: List<Interest> = emptyList(),
    val joinedCommunitiesCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)
