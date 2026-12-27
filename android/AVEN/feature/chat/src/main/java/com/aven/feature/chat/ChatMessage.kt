package com.aven.feature.chat

import android.net.Uri
import com.aven.core.model.MessageType
import com.aven.core.model.ViewLimit

data class ChatMessage(
    val id: String,
    val text: String?,
    val imageUri: Uri?,
    val isMine: Boolean,
    val timestamp: Long,
    val senderName: String = "",
    val mediaUrl: String? = null,
    val mediaDurationMs: Int? = null,
    val stickerGlyph: String? = null,
    val type: MessageType = MessageType.TEXT,
    val viewLimit: ViewLimit = ViewLimit.UNLIMITED,
    val myViewCount: Int = 0,
    val replyToMessageId: String? = null,
    val replyPreview: String? = null,
    val replySenderName: String? = null,
    val editedAt: Long? = null,
    val isDeleted: Boolean = false,
    val senderId: String = "",
    val seenCount: Int = 0,
    val lastSeenAt: Long? = null,
    val reactions: Map<String, Int> = emptyMap(),
    val myReaction: String? = null
)
