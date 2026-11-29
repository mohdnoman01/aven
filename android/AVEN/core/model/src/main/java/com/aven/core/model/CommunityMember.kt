package com.aven.core.model

enum class CommunityRole {
    ADMIN, MODERATOR, MEMBER
}

data class CommunityMember(
    val communityId: String,
    val userId: String,
    val role: CommunityRole = CommunityRole.MEMBER,
    val joinedAt: Long = System.currentTimeMillis()
)
