package com.aven.core.domain.repository

import com.aven.core.common.result.Resource
import com.aven.core.model.Message
import com.aven.core.model.MessageReceipt
import com.aven.core.model.MessageViewer
import com.aven.core.model.TypingEvent
import com.aven.core.model.ViewLimit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

interface MessageRepository {
    fun getMessages(roomId: String): Flow<Resource<List<Message>>>
    suspend fun getMessagePage(roomId: String, before: Long?, limit: Int): Resource<List<Message>>
    suspend fun sendMessage(roomId: String, content: String, replyToMessageId: String? = null): Resource<Message>
    suspend fun sendMediaMessage(
        roomId: String,
        messageType: String,
        body: String = "",
        mediaPath: String? = null,
        mediaMime: String? = null,
        mediaSizeBytes: Long? = null,
        mediaDurationMs: Int? = null,
        viewLimit: ViewLimit = ViewLimit.UNLIMITED,
        payloadJson: String = "{}"
    ): Resource<Message>
    suspend fun consumeMessageView(messageId: String): Resource<Boolean>
    suspend fun uploadMessageMedia(path: String, bytes: ByteArray, contentType: String): Resource<String>
    suspend fun editMessage(messageId: String, content: String): Resource<Message>
    suspend fun unsendMessage(messageId: String): Resource<Message>
    suspend fun markRoomSeen(roomId: String): Resource<Unit>
    suspend fun getReceiptSummary(roomId: String, messageIds: List<String>): Resource<List<MessageReceipt>>
    suspend fun getMessageViewers(messageId: String): Resource<List<MessageViewer>>
    suspend fun markRoomRead(roomId: String, messageId: String): Resource<Unit>
    suspend fun setMessageReaction(messageId: String, emoji: String?): Resource<Unit>
    suspend fun getMessageReactions(messageIds: List<String>): Resource<Map<String, List<Pair<String, String>>>>

    // Typing indicators (default no-ops so existing fakes/impls keep compiling).
    suspend fun broadcastTyping(roomId: String, displayName: String): Resource<Unit> = Resource.Success(Unit)
    fun typingEvents(roomId: String): Flow<TypingEvent> = emptyFlow()
    suspend fun leaveTyping(roomId: String): Resource<Unit> = Resource.Success(Unit)
}
