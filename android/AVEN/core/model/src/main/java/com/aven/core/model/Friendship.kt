package com.aven.core.model

enum class FriendshipStatus {
    PENDING, ACCEPTED, BLOCKED
}

data class Friendship(
    val id: String,
    val userId: String,
    val friendId: String,
    val status: FriendshipStatus = FriendshipStatus.PENDING,
    val createdAt: Long = System.currentTimeMillis()
)
