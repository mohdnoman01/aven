package com.aven.feature.chat

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aven.core.common.result.Resource
import com.aven.core.domain.repository.MessageRepository
import com.aven.core.model.Message
import com.aven.core.model.MessageType
import com.aven.core.model.ViewLimit
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

@HiltViewModel
class ChatViewModel @Inject constructor(
    private val messageRepository: MessageRepository
) : ViewModel() {

    var uiState = androidx.compose.runtime.mutableStateOf(ChatUiState())
        private set

    private var boundRoomId: String? = null
    private var observeJob: Job? = null

    fun bindRoom(roomId: String?, roomName: String?, currentUserId: String?) {
        val resolvedName = roomName?.takeIf { it.isNotBlank() } ?: "Messages"
        if (roomId.isNullOrBlank()) {
            if (boundRoomId == null) {
                uiState.value = uiState.value.copy(
                    roomId = null,
                    roomName = resolvedName,
                    messages = seedMessages(),
                    error = null,
                    loading = false
                )
            }
            return
        }
        if (boundRoomId == roomId) {
            uiState.value = uiState.value.copy(roomName = resolvedName)
            return
        }
        boundRoomId = roomId
        observeJob?.cancel()
        uiState.value = uiState.value.copy(roomId = roomId, roomName = resolvedName, loading = true, error = null, messages = emptyList())
        observeJob = viewModelScope.launch {
            messageRepository.getMessages(roomId).collect { result ->
                uiState.value = when (result) {
                    is Resource.Loading -> uiState.value.copy(loading = true, error = null)
                    is Resource.Error -> uiState.value.copy(loading = false, error = result.error.message)
                    is Resource.Success -> uiState.value.copy(
                        loading = false,
                        error = null,
                        messages = result.data.sortedByDescending { it.timestamp }.map { it.toUi(currentUserId) }
                    )
                }
            }
        }
    }

    fun onDraftChange(value: String) {
        uiState.value = uiState.value.copy(draft = value, error = null)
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

    fun sendMessage(
        now: Long = System.currentTimeMillis(),
        readBytes: (Uri) -> ByteArray? = { null },
        mimeType: (Uri) -> String? = { null }
    ) {
        val state = uiState.value
        val text = state.draft.trim()
        val images = state.selectedImageUris
        if ((text.isBlank() && images.isEmpty()) || state.sending) return
        val roomId = state.roomId
        if (roomId.isNullOrBlank()) {
            sendLocal(text, images, now)
            return
        }
        uiState.value = state.copy(sending = true, error = null)
        viewModelScope.launch {
            var failed: String? = null
            for ((index, uri) in images.withIndex()) {
                val bytes = runCatching { readBytes(uri) }.getOrNull()
                if (bytes == null || bytes.isEmpty()) {
                    failed = "Could not read selected photo."
                    break
                }
                val mime = mimeType(uri)?.takeIf { it.isNotBlank() } ?: "image/jpeg"
                val ext = mime.substringAfter('/', "jpg").takeIf { it.length in 2..5 } ?: "jpg"
                val path = "rooms/$roomId/$now-$index-${UUID.randomUUID()}.$ext"
                val upload = messageRepository.uploadMessageMedia(path, bytes, mime)
                if (upload is Resource.Error) {
                    failed = upload.error.message
                    break
                }
                val send = messageRepository.sendMediaMessage(
                    roomId = roomId,
                    messageType = "PHOTO",
                    body = "",
                    mediaPath = path,
                    mediaMime = mime,
                    mediaSizeBytes = bytes.size.toLong(),
                    mediaDurationMs = null,
                    viewLimit = ViewLimit.UNLIMITED,
                    payloadJson = "{}"
                )
                if (send is Resource.Error) {
                    failed = send.error.message
                    break
                }
            }
            if (failed == null && text.isNotBlank()) {
                val send = messageRepository.sendMessage(roomId, text)
                if (send is Resource.Error) failed = send.error.message
            }
            val current = uiState.value
            uiState.value = if (failed == null) {
                current.copy(draft = "", selectedImageUris = emptyList(), selectionHint = null, sending = false, error = null)
            } else {
                current.copy(sending = false, error = failed)
            }
        }
    }

    fun consumeImageView(message: ChatMessage) {
        if (uiState.value.roomId.isNullOrBlank()) return
        if (message.isMine || message.type != MessageType.PHOTO || message.viewLimit == ViewLimit.UNLIMITED) return
        if (message.myViewCount >= message.viewLimit.value) return
        viewModelScope.launch {
            when (messageRepository.consumeMessageView(message.id)) {
                is Resource.Success -> {
                    uiState.value = uiState.value.copy(
                        messages = uiState.value.messages.map {
                            if (it.id == message.id) it.copy(myViewCount = it.myViewCount + 1) else it
                        }
                    )
                }
                is Resource.Error -> Unit
                Resource.Loading -> Unit
            }
        }
    }

    private fun sendLocal(text: String, images: List<Uri>, now: Long) {
        val outgoing = buildList {
            images.forEachIndexed { index, uri ->
                add(ChatMessage(id = "local-${now + index}", text = null, imageUri = uri, isMine = true, timestamp = now + index))
            }
            if (text.isNotBlank()) {
                add(ChatMessage(id = "local-${now + images.size}", text = text, imageUri = null, isMine = true, timestamp = now + images.size))
            }
        }
        uiState.value = uiState.value.copy(
            messages = outgoing.asReversed() + uiState.value.messages,
            draft = "",
            selectedImageUris = emptyList(),
            selectionHint = null,
            sending = false
        )
    }
}

private fun Message.toUi(currentUserId: String?): ChatMessage = ChatMessage(
    id = id,
    text = content.ifBlank { null },
    imageUri = null,
    isMine = currentUserId != null && senderId == currentUserId,
    timestamp = timestamp,
    mediaUrl = mediaUrl,
    type = type,
    viewLimit = viewLimit,
    myViewCount = myViewCount
)

private fun seedMessages(now: Long = System.currentTimeMillis()): List<ChatMessage> = listOf(
    ChatMessage("seed-3", "See you in the room.", null, true, now - 60_000),
    ChatMessage("seed-2", "Drop the photo when you get a chance.", null, false, now - 120_000),
    ChatMessage("seed-1", "Hey, welcome to AVEN.", null, false, now - 180_000)
)
