package com.aven.core.model

data class Message(
    val id: String,
    val roomId: String,
    val senderId: String,
    val senderName: String,
    val senderAvatarUrl: String? = null,
    val content: String,
    val timestamp: Long = System.currentTimeMillis()
)
