package com.aven.core.model

data class PublicProfile(
    val id: String,
    val username: String,
    val displayName: String,
    val avatarUrl: String? = null,
    val bio: String? = null,
    val interests: List<String> = emptyList(),
    val friendshipState: String = "none",
    val followState: String = "none",
    val mutualFriendsCount: Int = 0,
    val mutualFriendsSample: List<String> = emptyList(),
    val isPrivate: Boolean = false,
    val friendshipId: String? = null
)
