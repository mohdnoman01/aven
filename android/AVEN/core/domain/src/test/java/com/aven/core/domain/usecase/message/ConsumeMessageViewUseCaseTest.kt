package com.aven.core.domain.usecase.message

import com.aven.core.common.result.Resource
import com.aven.core.domain.repository.MessageRepository
import com.aven.core.model.Message
import com.aven.core.model.ViewLimit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class ConsumeMessageViewUseCaseTest {

    @Test
    fun `delegates to repository`() = runBlocking {
        val repo = FakeRepo(consumeResult = Resource.Success(true))
        val useCase = ConsumeMessageViewUseCase(repo)

        val result = useCase("m1")

        assertEquals(Resource.Success(true), result)
        assertEquals("m1", repo.consumedId)
    }

    private class FakeRepo(private val consumeResult: Resource<Boolean>) : MessageRepository {
        var consumedId: String? = null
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
        override suspend fun sendMediaMessage(roomId: String, messageType: String, body: String, mediaPath: String?, mediaMime: String?, mediaSizeBytes: Long?, mediaDurationMs: Int?, viewLimit: ViewLimit, payloadJson: String): Resource<Message> = error("unused")
        override suspend fun consumeMessageView(messageId: String): Resource<Boolean> {
            consumedId = messageId
            return consumeResult
        }
        override suspend fun uploadMessageMedia(path: String, bytes: ByteArray, contentType: String): Resource<String> = error("unused")
    }
}
