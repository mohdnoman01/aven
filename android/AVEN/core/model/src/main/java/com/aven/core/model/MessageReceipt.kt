package com.aven.core.model

data class MessageReceipt(
    val messageId: String,
    val seenCount: Int = 0,
    val lastSeenAt: Long? = null
)

data class MessageViewer(
    val userId: String,
    val username: String,
    val displayName: String,
    val avatarUrl: String? = null,
    val seenAt: Long = 0L
)
