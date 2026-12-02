package com.aven.feature.chat

import android.net.Uri

data class ChatMessage(
    val id: String,
    val text: String?,
    val imageUri: Uri?,
    val isMine: Boolean,
    val timestamp: Long
)
