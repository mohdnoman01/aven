package com.aven.feature.chat

import android.net.Uri

data class ChatUiState(
    val roomId: String? = null,
    val roomName: String = "Messages",
    val loading: Boolean = false,
    val sending: Boolean = false,
    val error: String? = null,
    val messages: List<ChatMessage> = emptyList(),
    val draft: String = "",
    val selectedImageUris: List<Uri> = emptyList(),
    val selectionHint: String? = null,
    val replyingTo: ChatMessage? = null,
    val editingMessageId: String? = null,
    val isLoadingOlder: Boolean = false,
    val hasMoreOlder: Boolean = true,
    val isDirectBlocked: Boolean = false,
    val blockedUserIds: Set<String> = emptySet(),
    val isDirect: Boolean = false,
    val lastReadAtOpen: Long? = null,
    val mySeenAt: Long? = null,
    val members: Map<String, ChatMemberInfo> = emptyMap(),
    val typingName: String? = null,
    val playingMessageId: String? = null,
    val playbackPositionMs: Long = 0L,
    val playbackDurationMs: Long = 0L,
    val playbackSpeed: Float = 1f,
    val voiceUploading: Boolean = false
)
