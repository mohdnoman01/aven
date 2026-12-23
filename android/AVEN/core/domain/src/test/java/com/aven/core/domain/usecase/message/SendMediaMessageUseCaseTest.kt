package com.aven.core.domain.usecase.message

import com.aven.core.common.result.Resource
import com.aven.core.domain.repository.MessageRepository
import com.aven.core.model.Message
import com.aven.core.model.MessageType
import com.aven.core.model.ViewLimit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class SendMediaMessageUseCaseTest {

    @Test
    fun `delegates to repository`() = runBlocking {
        val expected = Message(id = "m1", roomId = "r1", senderId = "u1", senderName = "A", content = "hi", type = MessageType.PHOTO)
        val repo = FakeRepo(sendResult = Resource.Success(expected))
        val useCase = SendMediaMessageUseCase(repo)

        val result = useCase(
            roomId = "r1",
            messageType = "PHOTO",
            body = "hi",
            mediaPath = "path.jpg",
            mediaMime = "image/jpeg",
            mediaSizeBytes = 10,
            mediaDurationMs = null,
            viewLimit = ViewLimit.ONCE,
            payloadJson = "{}"
        )

        assertEquals(Resource.Success(expected), result)
        assertEquals("r1", repo.roomId)
        assertEquals("PHOTO", repo.messageType)
        assertEquals("path.jpg", repo.mediaPath)
        assertEquals(ViewLimit.ONCE, repo.viewLimit)
    }

    private class FakeRepo(private val sendResult: Resource<Message>) : MessageRepository {
        var roomId: String? = null
        var messageType: String? = null
        var mediaPath: String? = null
        var viewLimit: ViewLimit? = null
        override fun getMessages(roomId: String): Flow<Resource<List<Message>>> = flowOf(Resource.Success(emptyList()))
        override suspend fun sendMessage(roomId: String, content: String, replyToMessageId: String?): Resource<Message> = error("unused")
        override suspend fun getMessagePage(roomId: String, before: Long?, limit: Int): Resource<List<Message>> = error("unused")
        override suspend fun editMessage(messageId: String, content: String): Resource<Message> = error("unused")
        override suspend fun markRoomSeen(roomId: String): Resource<Unit> = error("unused")
        override suspend fun getReceiptSummary(roomId: String, messageIds: List<String>): Resource<List<com.aven.core.model.MessageReceipt>> = error("unused")
        override suspend fun getMessageViewers(messageId: String): Resource<List<com.aven.core.model.MessageViewer>> = error("unused")
        override suspend fun getMessageReactions(messageIds: List<String>): Resource<Map<String, List<Pair<String, String>>>> = error("unused")
        override suspend fun markRoomRead(roomId: String, messageId: String): Resource<Unit> = error("unused")
        override suspend fun setMessageReaction(messageId: String, emoji: String?): Resource<Unit> = error("unused")
        override suspend fun unsendMessage(messageId: String): Resource<Message> = error("unused")
        override suspend fun sendMediaMessage(roomId: String, messageType: String, body: String, mediaPath: String?, mediaMime: String?, mediaSizeBytes: Long?, mediaDurationMs: Int?, viewLimit: ViewLimit, payloadJson: String): Resource<Message> {
            this.roomId = roomId
            this.messageType = messageType
            this.mediaPath = mediaPath
            this.viewLimit = viewLimit
            return sendResult
        }
        override suspend fun consumeMessageView(messageId: String): Resource<Boolean> = error("unused")
        override suspend fun uploadMessageMedia(path: String, bytes: ByteArray, contentType: String): Resource<String> = error("unused")
    }
}
