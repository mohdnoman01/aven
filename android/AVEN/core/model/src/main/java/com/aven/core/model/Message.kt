package com.aven.core.model

enum class MessageType { TEXT, PHOTO, VIDEO, AUDIO, STICKER, GIF, SYSTEM }

enum class ViewLimit(val value: Int) {
    UNLIMITED(0), ONCE(1), TWICE(2);

    companion object {
        fun fromValue(value: Int?): ViewLimit = entries.firstOrNull { it.value == value } ?: UNLIMITED
    }
}

data class Message(
    val id: String,
    val roomId: String,
    val senderId: String,
    val senderName: String,
    val senderAvatarUrl: String? = null,
    val content: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val type: MessageType = MessageType.TEXT,
    val mediaUrl: String? = null,
    val mediaMime: String? = null,
    val mediaDurationMs: Int? = null,
    val viewLimit: ViewLimit = ViewLimit.UNLIMITED,
    val myViewCount: Int = 0,
    val payloadJson: String = "{}",
    val replyToMessageId: String? = null,
    val editedAt: Long? = null,
    val isDeleted: Boolean = false
)

/** Ephemeral "someone is typing" signal (broadcast channel, never persisted). */
data class TypingEvent(
    val userId: String,
    val displayName: String
)
