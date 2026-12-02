package com.aven.feature.chat

import android.net.Uri
import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class ChatViewModel @Inject constructor() : ViewModel() {

    var uiState = androidx.compose.runtime.mutableStateOf(ChatUiState(messages = seedMessages()))
        private set

    fun onDraftChange(value: String) {
        uiState.value = uiState.value.copy(draft = value)
    }

    fun addImages(uris: List<Uri>, maxItems: Int) {
        val current = uiState.value.selectedImageUris
        val remaining = (maxItems - current.size).coerceAtLeast(0)
        val accepted = uris.filterNot { it in current }.take(remaining)
        val hitCap = uris.filterNot { it in current }.size > remaining
        uiState.value = uiState.value.copy(
            selectedImageUris = current + accepted,
            selectionHint = if (hitCap) "You can send up to 10 photos at a time" else null
        )
    }

    fun removeImage(uri: Uri) {
        uiState.value = uiState.value.copy(
            selectedImageUris = uiState.value.selectedImageUris.filterNot { it == uri },
            selectionHint = null
        )
    }

    fun dismissSelectionHint() {
        uiState.value = uiState.value.copy(selectionHint = null)
    }

    fun sendMessage(now: Long = System.currentTimeMillis()) {
        val state = uiState.value
        val text = state.draft.trim()
        val images = state.selectedImageUris
        if (text.isBlank() && images.isEmpty()) return
        val outgoing = buildList {
            images.forEachIndexed { index, uri ->
                add(ChatMessage(id = "local-${now + index}", text = null, imageUri = uri, isMine = true, timestamp = now + index))
            }
            if (text.isNotBlank()) {
                add(ChatMessage(id = "local-${now + images.size}", text = text, imageUri = null, isMine = true, timestamp = now + images.size))
            }
        }
        uiState.value = state.copy(
            messages = outgoing.asReversed() + state.messages,
            draft = "",
            selectedImageUris = emptyList(),
            selectionHint = null
        )
    }
}

// TODO: remove when a repository exists.
private fun seedMessages(now: Long = System.currentTimeMillis()): List<ChatMessage> = listOf(
    ChatMessage("seed-3", "See you in the room.", null, true, now - 60_000),
    ChatMessage("seed-2", "Drop the photo when you get a chance.", null, false, now - 120_000),
    ChatMessage("seed-1", "Hey, welcome to AVEN.", null, false, now - 180_000)
)
