package com.aven.core.network.supabase

data class SupabaseRoom(
    val id: String,
    val communityId: String,
    val name: String,
    val type: String
)

data class SupabaseMessage(
    val id: String,
    val roomId: String,
    val senderId: String,
    val senderName: String,
    val senderAvatarUrl: String?,
    val body: String,
    val createdAt: Long
)
