package com.aven.core.model

enum class RoomRole { OWNER, ADMIN, MEMBER }

data class RoomSummary(
    val id: String,
    val name: String,
    val type: RoomType = RoomType.TEXT,
    val communityId: String,
    val description: String? = null,
    val tags: List<String> = emptyList(),
    val rules: String? = null,
    val callsEnabled: Boolean = false,
    val memberCount: Int = 0,
    val myRole: RoomRole? = null,
    val joined: Boolean = false,
    val isDirect: Boolean = false
)

data class RoomMember(
    val userId: String,
    val username: String,
    val displayName: String,
    val avatarUrl: String? = null,
    val role: RoomRole = RoomRole.MEMBER,
    val joinedAt: Long = 0L
)

data class DiscoverRoom(
    val id: String,
    val name: String,
    val type: RoomType = RoomType.TEXT,
    val communityId: String,
    val description: String? = null,
    val tags: List<String> = emptyList(),
    val memberCount: Int = 0,
    val lastActivityAt: Long? = null,
    val joined: Boolean = false
)
