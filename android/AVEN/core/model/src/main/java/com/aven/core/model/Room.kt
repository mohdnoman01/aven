package com.aven.core.model

enum class RoomType {
    TEXT, VOICE, CALL
}

data class Room(
    val id: String,
    val communityId: String,
    val name: String,
    val type: RoomType = RoomType.TEXT,
    val isDirect: Boolean = false,
    val activeUserCount: Int = 0,
    val lastActivityAt: Long? = null,
    val lastMessagePreview: String? = null
)
