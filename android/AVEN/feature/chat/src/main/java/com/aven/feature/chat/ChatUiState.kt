package com.aven.feature.chat

import android.net.Uri

data class ChatUiState(
    val messages: List<ChatMessage> = emptyList(),
    val draft: String = "",
    val selectedImageUris: List<Uri> = emptyList(),
    val selectionHint: String? = null
)
