package com.aven.core.network.supabase

data class SupabaseRoom(
    val id: String,
    val communityId: String,
    val name: String,
    val type: String,
    val isDirect: Boolean = false,
    val dmKey: String? = null,
    val lastActivityAt: Long? = null,
    val lastMessagePreview: String? = null
)

data class SupabaseMessage(
    val id: String,
    val roomId: String,
    val senderId: String,
    val senderName: String,
    val senderAvatarUrl: String? = null,
    val body: String,
    val createdAt: Long,
    val type: String = "TEXT",
    val mediaPath: String? = null,
    val mediaMime: String? = null,
    val mediaDurationMs: Int? = null,
    val viewLimit: Int = 0,
    val myViewCount: Int = 0,
    val payloadJson: String = "{}",
    val replyToMessageId: String? = null,
    val editedAt: Long? = null,
    val deletedAt: Long? = null
)
