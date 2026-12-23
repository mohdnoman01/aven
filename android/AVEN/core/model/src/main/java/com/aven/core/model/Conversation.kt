package com.aven.core.model

data class Conversation(
    val roomId: String,
    val kind: String,
    val name: String,
    val avatarPath: String? = null,
    val peerId: String? = null,
    val peerUsername: String? = null,
    val peerDisplayName: String? = null,
    val peerAvatarUrl: String? = null,
    val lastMessagePreview: String? = null,
    val lastMessageAt: Long? = null,
    val unreadCount: Int = 0,
    val muted: Boolean = false,
    val notifyLevel: String = "REPLIES"
)
