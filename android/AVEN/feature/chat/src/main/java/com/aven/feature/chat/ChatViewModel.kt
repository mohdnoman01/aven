package com.aven.feature.chat

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aven.core.common.result.Resource
import com.aven.core.domain.repository.MessageRepository
import com.aven.core.domain.repository.RoomAdminRepository
import com.aven.core.domain.repository.SafetyRepository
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
    private val messageRepository: MessageRepository,
    private val safetyRepository: SafetyRepository,
    private val roomAdminRepository: RoomAdminRepository
) : ViewModel() {

    var uiState = androidx.compose.runtime.mutableStateOf(ChatUiState())
        private set

    private var boundRoomId: String? = null
    private var observeJob: Job? = null
    private var olderMessages: List<Message> = emptyList()
    private var lastFlowData: List<Message> = emptyList()
    private val receiptCache = mutableMapOf<String, com.aven.core.model.MessageReceipt>()
    private var seenMarkedForRoom: String? = null
    private val reactionCache = mutableMapOf<String, Map<String, Int>>()
    private val myReactionCache = mutableMapOf<String, String?>()
    private var uiUserId: String? = null
    private var olderExhausted = false
    private var initialWindowSeen = false
    private var typingJob: Job? = null
    private var typingClearJob: Job? = null
    private var lastTypingSentAt = 0L
    private val voicePlayer = VoicePlayer()
    private var playbackJob: Job? = null
    private var playerMessageId: String? = null

    init {
        voicePlayer.onCompletion = {
            playbackJob?.cancel()
            playerMessageId = null
            uiState.value = uiState.value.copy(
                playingMessageId = null,
                playbackPositionMs = 0L
            )
        }
    }

    companion object {
        const val OLDER_PAGE_SIZE = 50
        const val INITIAL_WINDOW = 100
    }

    fun bindRoom(roomId: String?, roomName: String?, currentUserId: String?) {
        val resolvedName = roomName?.takeIf { it.isNotBlank() } ?: "Messages"
        if (roomId.isNullOrBlank()) {
            boundRoomId?.let { previous -> viewModelScope.launch { messageRepository.leaveTyping(previous) } }
            boundRoomId = null
            observeJob?.cancel()
            typingJob?.cancel()
            stopPlayback()
            olderMessages = emptyList()
            lastFlowData = emptyList()
            olderExhausted = false
            initialWindowSeen = false
            uiState.value = ChatUiState(roomId = null, roomName = "Messages", messages = emptyList())
            return
        }
        if (boundRoomId == roomId) {
            uiState.value = uiState.value.copy(roomName = resolvedName)
            return
        }
        boundRoomId = roomId
        observeJob?.cancel()
        typingJob?.cancel()
        stopPlayback()
        viewModelScope.launch { refreshBlockedIds() }
        olderMessages = emptyList()
        lastFlowData = emptyList()
        olderExhausted = false
        initialWindowSeen = false
        uiUserId = currentUserId
        uiState.value = uiState.value.copy(roomId = roomId, roomName = resolvedName, loading = true, error = null, messages = emptyList(), isLoadingOlder = false, hasMoreOlder = true, lastReadAtOpen = null)
        viewModelScope.launch {
            val membersResult = roomAdminRepository.getRoomMembers(roomId, limit = 100)
            if (membersResult is Resource.Success) {
                val map = membersResult.data.associate { member ->
                    member.userId to ChatMemberInfo(
                        userId = member.userId,
                        displayName = member.displayName,
                        avatarUrl = member.avatarUrl
                    )
                }
                uiState.value = uiState.value.copy(members = map)
            }
        }
        observeJob = viewModelScope.launch {
            messageRepository.getMessages(roomId).collect { result ->
                when (result) {
                    is Resource.Loading -> uiState.value = uiState.value.copy(loading = true)
                    is Resource.Error -> uiState.value = uiState.value.copy(loading = false, error = result.error.message)
                    is Resource.Success -> {
                        lastFlowData = result.data
                        updateDirectBlocked()
                        if (!initialWindowSeen) {
                            initialWindowSeen = true
                            if (result.data.size < INITIAL_WINDOW) olderExhausted = true
                        }
                        if (seenMarkedForRoom != roomId) {
                            seenMarkedForRoom = roomId
                            val firstSeen = result.data
                                .filter { it.senderId != uiUserId }
                                .minOfOrNull { it.timestamp }
                            uiState.value = uiState.value.copy(
                                isDirect = result.data.firstOrNull()?.let { false } ?: uiState.value.isDirect,
                                lastReadAtOpen = firstSeen?.let { it - 1 }
                            )
                            if (uiState.value.lastReadAtOpen == null) {
                                uiState.value = uiState.value.copy(lastReadAtOpen = Long.MAX_VALUE)
                            }
                            viewModelScope.launch {
                                messageRepository.markRoomSeen(roomId)
                                val newestId = result.data.maxByOrNull { it.timestamp }?.id
                                if (newestId != null) messageRepository.markRoomRead(roomId, newestId)
                                refreshReceipts(roomId)
                                refreshReactions(result.data.map { it.id })
                            }
                        } else {
                            viewModelScope.launch {
                                refreshReceipts(roomId)
                                refreshReactions(result.data.map { it.id })
                            }
                        }
                        renderMessages(error = null)
                    }
                }
            }
        }
        startTypingObserver(roomId)
    }

    private fun startTypingObserver(roomId: String) {
        typingJob?.cancel()
        typingClearJob?.cancel()
        lastTypingSentAt = 0L
        typingJob = viewModelScope.launch {
            messageRepository.typingEvents(roomId).collect { event ->
                if (event.userId == uiUserId || event.userId.isBlank()) return@collect
                uiState.value = uiState.value.copy(
                    typingName = event.displayName.ifBlank { "Someone" }
                )
                typingClearJob?.cancel()
                typingClearJob = viewModelScope.launch {
                    kotlinx.coroutines.delay(4_000L)
                    uiState.value = uiState.value.copy(typingName = null)
                }
            }
        }
    }

    fun leaveTyping() {
        val roomId = boundRoomId ?: return
        typingJob?.cancel()
        typingClearJob?.cancel()
        uiState.value = uiState.value.copy(typingName = null)
        viewModelScope.launch { messageRepository.leaveTyping(roomId) }
    }

    override fun onCleared() {
        super.onCleared()
        voicePlayer.release()
        playbackJob?.cancel()
    }

    fun loadOlder() {
        if (uiState.value.isLoadingOlder || olderExhausted) return
        val roomId = boundRoomId ?: return
        val oldest = (lastFlowData + olderMessages).minOfOrNull { it.timestamp } ?: return
        uiState.value = uiState.value.copy(isLoadingOlder = true)
        viewModelScope.launch {
            when (val result = messageRepository.getMessagePage(roomId, oldest, OLDER_PAGE_SIZE)) {
                is Resource.Success -> {
                    olderMessages = (olderMessages + result.data).distinctBy { it.id }
                    if (result.data.size < OLDER_PAGE_SIZE) olderExhausted = true
                    uiState.value = uiState.value.copy(isLoadingOlder = false)
                    renderMessages(error = null)
                }
                is Resource.Error -> uiState.value = uiState.value.copy(isLoadingOlder = false, error = result.error.message)
                Resource.Loading -> uiState.value = uiState.value.copy(isLoadingOlder = false)
            }
        }
    }

    private fun renderMessages(error: String? = uiState.value.error) {
        val combined = (lastFlowData + olderMessages).distinctBy { it.id }
        val receipts = receiptCache
        uiState.value = uiState.value.copy(
            loading = false,
            error = error,
            messages = combined.sortedByDescending { it.timestamp }.map { msg ->
                val ui = msg.toUi(uiUserId, combined)
                val receipt = receipts[msg.id]
                ui.copy(
                    seenCount = receipt?.seenCount ?: 0,
                    lastSeenAt = receipt?.lastSeenAt,
                    reactions = reactionCache[msg.id].orEmpty(),
                    myReaction = myReactionCache[msg.id]
                )
            },
            hasMoreOlder = !olderExhausted
        )
    }

    fun toggleHeartReaction(message: ChatMessage) {
        val current = myReactionCache[message.id]
        val next = if (current == "heart") null else "heart"
        applyReaction(message.id, next)
    }

    fun setReaction(messageId: String, emoji: String?) {
        applyReaction(messageId, emoji)
    }

    private fun applyReaction(messageId: String, emoji: String?) {
        val previousMine = myReactionCache[messageId]
        val previousCounts = reactionCache[messageId].orEmpty()
        // Optimistic update with rollback on failure.
        val nextCounts = previousCounts.toMutableMap()
        previousMine?.let { code -> nextCounts[code] = (nextCounts[code] ?: 0) - 1 }
        if (emoji != null) nextCounts[emoji] = (nextCounts[emoji] ?: 0) + 1
        myReactionCache[messageId] = emoji
        reactionCache[messageId] = nextCounts.filterValues { it > 0 }
        renderMessages()
        viewModelScope.launch {
            val result = messageRepository.setMessageReaction(messageId, emoji)
            if (result is Resource.Error) {
                myReactionCache[messageId] = previousMine
                reactionCache[messageId] = previousCounts
                renderMessages()
                uiState.value = uiState.value.copy(error = result.error.message)
            }
        }
    }

    private suspend fun refreshReactions(messageIds: List<String>) {
        val result = messageRepository.getMessageReactions(messageIds)
        val data = (result as? Resource.Success)?.data ?: return
        val me = uiUserId ?: return
        data.forEach { (messageId, pairs) ->
            reactionCache[messageId] = pairs.groupingBy { it.second }.eachCount()
            myReactionCache[messageId] = pairs.firstOrNull { it.first == me }?.second
        }
    }

    private suspend fun refreshReceipts(roomId: String) {
        val ids = (lastFlowData + olderMessages).map { it.id }
        if (ids.isEmpty()) return
        val result = messageRepository.getReceiptSummary(roomId, ids)
        if (result is Resource.Success) {
            result.data.forEach { receiptCache[it.messageId] = it }
            renderMessages()
        }
    }

    var viewersForMessage: List<com.aven.core.model.MessageViewer> = emptyList()
        private set
    var viewersLoading: Boolean = false
        private set

    fun loadViewers(messageId: String) {
        viewModelScope.launch {
            viewersLoading = true
            val result = messageRepository.getMessageViewers(messageId)
            viewersForMessage = (result as? Resource.Success)?.data.orEmpty()
            viewersLoading = false
        }
    }

    suspend fun refreshBlockedIds() {
        val result = safetyRepository.getBlockedUsers()
        if (result is Resource.Success) {
            val ids = result.data.map { it.id }.toSet()
            uiState.value = uiState.value.copy(blockedUserIds = ids)
            updateDirectBlocked()
        }
    }

    private fun updateDirectBlocked() {
        val state = uiState.value
        val blocked = state.messages.any { it.senderId.isNotBlank() && it.senderId in state.blockedUserIds }
        if (blocked != state.isDirectBlocked) {
            uiState.value = state.copy(isDirectBlocked = blocked)
        }
    }

    fun onDraftChange(value: String) {
        uiState.value = uiState.value.copy(draft = value, error = null)
        val roomId = boundRoomId
        if (value.isNotEmpty() && roomId != null) {
            val now = System.currentTimeMillis()
            if (now - lastTypingSentAt >= 2_500L) {
                lastTypingSentAt = now
                val myName = uiUserId?.let { uiState.value.members[it]?.displayName }
                    ?.takeIf { it.isNotBlank() } ?: "Someone"
                viewModelScope.launch { messageRepository.broadcastTyping(roomId, myName) }
            }
        }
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

    fun startReply(message: ChatMessage) {
        if (message.isDeleted) return
        uiState.value = uiState.value.copy(replyingTo = message, editingMessageId = null, error = null)
    }

    fun startEdit(message: ChatMessage) {
        if (!message.isMine || message.isDeleted || message.type != MessageType.TEXT) return
        uiState.value = uiState.value.copy(editingMessageId = message.id, draft = message.text.orEmpty(), replyingTo = null, error = null)
    }

    fun cancelComposerContext() {
        uiState.value = uiState.value.copy(replyingTo = null, editingMessageId = null)
    }

    fun reportMessage(message: ChatMessage) {
        if (uiState.value.sending) return
        viewModelScope.launch {
            val result = safetyRepository.reportContent(
                com.aven.core.model.ReportTargetType.MESSAGE,
                message.id,
                com.aven.core.model.ReportReason.OTHER,
                null
            )
            if (result is Resource.Error) {
                uiState.value = uiState.value.copy(error = result.error.message)
            }
        }
    }

    fun deleteMessageForRoom(message: ChatMessage) {
        viewModelScope.launch {
            when (val result = roomAdminRepository.deleteMessage(message.id)) {
                is Resource.Error -> uiState.value = uiState.value.copy(error = result.error.message)
                is Resource.Success -> Unit
                Resource.Loading -> Unit
            }
        }
    }

    fun unsendMessage(message: ChatMessage) {
        if (!message.isMine || message.isDeleted || uiState.value.sending) return
        uiState.value = uiState.value.copy(sending = true, error = null)
        viewModelScope.launch {
            val result = messageRepository.unsendMessage(message.id)
            uiState.value = when (result) {
                is Resource.Success -> uiState.value.copy(sending = false, replyingTo = uiState.value.replyingTo?.takeIf { it.id != message.id }, editingMessageId = uiState.value.editingMessageId?.takeIf { it != message.id })
                is Resource.Error -> uiState.value.copy(sending = false, error = result.error.message)
                Resource.Loading -> uiState.value.copy(sending = false)
            }
        }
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
            uiState.value = state.copy(error = "Open a room to start chatting.", draft = "", selectedImageUris = emptyList(), replyingTo = null, editingMessageId = null)
            return
        }
        val editingId = state.editingMessageId
        if (editingId != null) {
            if (text.isBlank()) return
            uiState.value = state.copy(sending = true, error = null)
            viewModelScope.launch {
                val result = messageRepository.editMessage(editingId, text)
                uiState.value = when (result) {
                    is Resource.Success -> uiState.value.copy(draft = "", sending = false, editingMessageId = null, error = null)
                    is Resource.Error -> uiState.value.copy(sending = false, error = result.error.message)
                    Resource.Loading -> uiState.value.copy(sending = false)
                }
            }
            return
        }
        val replyToId = state.replyingTo?.id
        // Clear the draft *before* launching the send: once the IME sees an
        // empty field it drops its composing region, so the just-sent text
        // cannot come back from the keyboard.
        uiState.value = state.copy(sending = true, error = null, draft = "", selectedImageUris = emptyList(), replyingTo = null)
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
                // Storage + RPC contract: <roomId>/<senderId>/<file> (was a
                // hardcoded placeholder path that the server always rejected).
                val senderId = uiUserId
                if (senderId.isNullOrBlank()) {
                    failed = "Your session isn't ready yet. Try again in a moment."
                    break
                }
                val path = "$roomId/$senderId/${UUID.randomUUID()}.$ext"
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
                val send = messageRepository.sendMessage(roomId, text, replyToId)
                if (send is Resource.Error) failed = send.error.message
            }
            uiState.value = if (failed == null) {
                val current = uiState.value.draft
                uiState.value.copy(
                    draft = if (current == text) "" else current,
                    selectedImageUris = emptyList(),
                    selectionHint = null,
                    sending = false,
                    error = null,
                    replyingTo = null
                )
            } else {
                uiState.value.copy(draft = text, selectedImageUris = images, replyingTo = state.replyingTo, sending = false, error = failed)
            }
        }
    }

    /** First-party sticker pack: glyph stickers sent as STICKER messages. */
    fun sendSticker(stickerId: String, glyph: String) {
        val state = uiState.value
        val roomId = state.roomId
        if (roomId.isNullOrBlank() || state.sending || state.isDirectBlocked) return
        // Built by hand (ids/glyphs are first-party constants) so unit tests
        // on the JVM never touch android.jar's org.json stubs.
        fun esc(value: String) = value.replace("\\", "\\\\").replace("\"", "\\\"")
        val payload = "{\"sticker_id\":\"${esc(stickerId)}\",\"glyph\":\"${esc(glyph)}\"}"
        uiState.value = state.copy(sending = true, error = null)
        viewModelScope.launch {
            val result = messageRepository.sendMediaMessage(
                roomId = roomId,
                messageType = "STICKER",
                body = "",
                mediaPath = null,
                mediaMime = null,
                mediaSizeBytes = null,
                mediaDurationMs = null,
                viewLimit = ViewLimit.UNLIMITED,
                payloadJson = payload
            )
            uiState.value = when (result) {
                is Resource.Success -> uiState.value.copy(sending = false, error = null)
                is Resource.Error -> uiState.value.copy(sending = false, error = result.error.message)
                Resource.Loading -> uiState.value.copy(sending = false)
            }
        }
    }

    fun sendVoiceNote(bytes: ByteArray, durationMs: Int, onDone: (Boolean) -> Unit) {
        val state = uiState.value
        val roomId = state.roomId
        if (roomId.isNullOrBlank() || state.voiceUploading || bytes.isEmpty()) {
            onDone(false)
            return
        }
        val senderId = uiUserId
        if (senderId.isNullOrBlank()) {
            uiState.value = state.copy(error = "Your session isn't ready yet. Try again in a moment.")
            onDone(false)
            return
        }
        uiState.value = state.copy(voiceUploading = true, sending = true, error = null)
        viewModelScope.launch {
            val path = "$roomId/$senderId/${UUID.randomUUID()}.m4a"
            val upload = messageRepository.uploadMessageMedia(path, bytes, "audio/mp4")
            val sendResult = if (upload is Resource.Success) {
                messageRepository.sendMediaMessage(
                    roomId = roomId,
                    messageType = "AUDIO",
                    body = "",
                    mediaPath = path,
                    mediaMime = "audio/mp4",
                    mediaSizeBytes = bytes.size.toLong(),
                    mediaDurationMs = durationMs.coerceIn(1, 300_000),
                    viewLimit = ViewLimit.UNLIMITED,
                    payloadJson = "{}"
                )
            } else upload
            val ok = sendResult is Resource.Success
            uiState.value = uiState.value.copy(
                voiceUploading = false,
                sending = false,
                error = (sendResult as? Resource.Error)?.error?.message
            )
            onDone(ok)
        }
    }

    fun toggleVoicePlayback(message: ChatMessage) {
        val url = message.mediaUrl ?: return
        if (playerMessageId == message.id && voicePlayer.isPlaying()) {
            voicePlayer.pause()
            playbackJob?.cancel()
            uiState.value = uiState.value.copy(playingMessageId = null)
            return
        }
        if (playerMessageId == message.id) {
            voicePlayer.play()
            uiState.value = uiState.value.copy(playingMessageId = message.id)
            startPlaybackTicker()
            return
        }
        stopPlayback()
        playerMessageId = message.id
        voicePlayer.load(url)
        voicePlayer.setSpeed(uiState.value.playbackSpeed)
        voicePlayer.play()
        uiState.value = uiState.value.copy(
            playingMessageId = message.id,
            playbackDurationMs = message.mediaDurationMs?.toLong() ?: voicePlayer.durationMs(),
            playbackPositionMs = 0L
        )
        startPlaybackTicker()
    }

    fun seekVoicePlayback(message: ChatMessage, positionMs: Long) {
        if (playerMessageId != message.id) return
        voicePlayer.seekTo(positionMs)
        uiState.value = uiState.value.copy(playbackPositionMs = positionMs)
    }

    fun cyclePlaybackSpeed() {
        val current = uiState.value.playbackSpeed
        val next = when (current) {
            1f -> 1.5f
            1.5f -> 2f
            2f -> 0.5f
            else -> 1f
        }
        voicePlayer.setSpeed(next)
        uiState.value = uiState.value.copy(playbackSpeed = next)
    }

    fun stopPlayback() {
        playbackJob?.cancel()
        playbackJob = null
        if (playerMessageId != null) {
            runCatching { voicePlayer.pause() }
            playerMessageId = null
        }
        if (uiState.value.playingMessageId != null) {
            uiState.value = uiState.value.copy(playingMessageId = null, playbackPositionMs = 0L)
        }
    }

    private fun startPlaybackTicker() {
        playbackJob?.cancel()
        playbackJob = viewModelScope.launch {
            while (true) {
                kotlinx.coroutines.delay(250L)
                if (playerMessageId == null) break
                uiState.value = uiState.value.copy(
                    playbackPositionMs = voicePlayer.positionMs(),
                    playbackDurationMs = uiState.value.playbackDurationMs
                        .takeIf { it > 0L } ?: voicePlayer.durationMs()
                )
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
}

private fun Message.toUi(currentUserId: String?, all: List<Message>): ChatMessage {
    val reply = replyToMessageId?.let { id -> all.firstOrNull { it.id == id } }
    return ChatMessage(
        id = id,
        text = content.ifBlank { null },
        imageUri = null,
        isMine = currentUserId != null && senderId == currentUserId,
        timestamp = timestamp,
        senderName = senderName,
        mediaUrl = mediaUrl,
        mediaDurationMs = mediaDurationMs,
        stickerGlyph = if (type == MessageType.STICKER) {
            runCatching { org.json.JSONObject(payloadJson).optString("glyph") }.getOrDefault("")
                .takeIf { it.isNotBlank() }
        } else null,
        type = type,
        viewLimit = viewLimit,
        myViewCount = myViewCount,
        replyToMessageId = replyToMessageId,
        replyPreview = reply?.previewText(),
        replySenderName = reply?.senderName?.takeIf { it.isNotBlank() },
        editedAt = editedAt,
        isDeleted = isDeleted,
        senderId = senderId
    )
}

private fun Message.previewText(): String = when {
    isDeleted -> "Message unsent"
    type == MessageType.PHOTO -> "Photo"
    type == MessageType.VIDEO -> "Video"
    type == MessageType.AUDIO -> "Voice message"
    type == MessageType.STICKER -> "Sticker"
    content.isNotBlank() -> content
    else -> "Message"
}
