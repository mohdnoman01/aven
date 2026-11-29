package com.aven.core.model

data class Friend(
    val user: User,
    val friendshipId: String? = null,
    val status: FriendshipStatus? = null,
    val incoming: Boolean = false
)
