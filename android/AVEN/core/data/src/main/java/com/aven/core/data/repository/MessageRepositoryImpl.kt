package com.aven.core.data.repository

import com.aven.core.common.result.Resource
import com.aven.core.data.error.toAppError
import com.aven.core.data.mapper.toDomain
import com.aven.core.domain.repository.MessageRepository
import com.aven.core.model.Message
import com.aven.core.model.MessageReceipt
import com.aven.core.model.MessageViewer
import com.aven.core.model.ViewLimit
import com.aven.core.network.supabase.SupabaseRoomDataSource
import com.aven.core.network.supabase.SupabaseStorageDataSource
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class MessageRepositoryImpl @Inject constructor(
    private val dataSource: SupabaseRoomDataSource,
    private val storageDataSource: SupabaseStorageDataSource
) : MessageRepository {
    override fun getMessages(roomId: String): Flow<Resource<List<Message>>> =
        dataSource.observeMessages(roomId)
            .map { messages ->
                val success: Resource<List<Message>> = Resource.Success(messages.map { it.toDomain().withResolvedMedia() })
                success
            }
            .onStart { emit(Resource.Loading) }
            .catch { throwable ->
            if (throwable is CancellationException) throw throwable
            emit(Resource.Error(throwable.toAppError()))
        }

    override suspend fun getMessagePage(roomId: String, before: Long?, limit: Int): Resource<List<Message>> = call {
        dataSource.getMessagesPage(roomId, before, limit).map { it.toDomain().withResolvedMedia() }
    }

    override suspend fun markRoomSeen(roomId: String): Resource<Unit> = call {
        dataSource.markRoomSeen(roomId)
    }

    override suspend fun markRoomRead(roomId: String, messageId: String): Resource<Unit> = call {
        dataSource.markRoomRead(roomId, messageId)
    }

    override suspend fun setMessageReaction(messageId: String, emoji: String?): Resource<Unit> = call {
        dataSource.setMessageReaction(messageId, emoji)
    }

    override suspend fun getMessageReactions(messageIds: List<String>): Resource<Map<String, List<Pair<String, String>>>> = call {
        dataSource.getMessageReactions(messageIds)
    }

    override suspend fun getReceiptSummary(roomId: String, messageIds: List<String>): Resource<List<MessageReceipt>> = call {
        dataSource.getReceiptSummary(roomId, messageIds).map { (id, pair) ->
            MessageReceipt(messageId = id, seenCount = pair.first, lastSeenAt = pair.second)
        }
    }

    override suspend fun getMessageViewers(messageId: String): Resource<List<MessageViewer>> = call {
        dataSource.getMessageViewers(messageId).map { row ->
            fun str(key: String): String =
                row[key]?.let { (it as? kotlinx.serialization.json.JsonPrimitive)?.content } ?: ""
            MessageViewer(
                userId = str("user_id"),
                username = str("username"),
                displayName = str("display_name"),
                avatarUrl = str("avatar_url").takeIf { it.isNotBlank() },
                seenAt = str("seen_at").let {
                    runCatching { java.time.Instant.parse(it).toEpochMilli() }.getOrDefault(0L)
                }
            )
        }
    }

    private suspend fun Message.withResolvedMedia(): Message {
        val path = mediaUrl
        return if (path.isNullOrBlank() || path.startsWith("http") || isDeleted) this
        else copy(mediaUrl = storageDataSource.signedUrl(path))
    }

    override suspend fun sendMessage(roomId: String, content: String, replyToMessageId: String?): Resource<Message> = call {
        dataSource.sendMessage(roomId, content, replyToMessageId).toDomain()
    }

    override suspend fun sendMediaMessage(
        roomId: String,
        messageType: String,
        body: String,
        mediaPath: String?,
        mediaMime: String?,
        mediaSizeBytes: Long?,
        mediaDurationMs: Int?,
        viewLimit: ViewLimit,
        payloadJson: String
    ): Resource<Message> = call {
        val payload = runCatching { Json.parseToJsonElement(payloadJson).jsonObject }.getOrDefault(buildJsonObject {})
        dataSource.sendMediaMessage(
            roomId = roomId,
            messageType = messageType,
            body = body,
            mediaPath = mediaPath,
            mediaMime = mediaMime,
            mediaSizeBytes = mediaSizeBytes,
            mediaDurationMs = mediaDurationMs,
            viewLimit = viewLimit.value,
            payload = payload
        ).toDomain()
    }

    override suspend fun consumeMessageView(messageId: String): Resource<Boolean> = call {
        dataSource.consumeMessageView(messageId)
    }

    override suspend fun uploadMessageMedia(path: String, bytes: ByteArray, contentType: String): Resource<String> = call {
        storageDataSource.uploadMessageMedia(path, bytes, contentType)
    }

    override suspend fun editMessage(messageId: String, content: String): Resource<Message> = call {
        dataSource.editMessage(messageId, content).toDomain()
    }

    override suspend fun unsendMessage(messageId: String): Resource<Message> = call {
        dataSource.unsendMessage(messageId).toDomain()
    }

    override suspend fun broadcastTyping(roomId: String, displayName: String): Resource<Unit> = call {
        dataSource.broadcastTyping(roomId, displayName)
    }

    override fun typingEvents(roomId: String): Flow<com.aven.core.model.TypingEvent> =
        dataSource.typingEvents(roomId)
            .map { row ->
                com.aven.core.model.TypingEvent(
                    userId = row["user_id"]?.jsonPrimitive?.content.orEmpty(),
                    displayName = row["name"]?.jsonPrimitive?.content.orEmpty()
                )
            }
            .catch { throwable ->
                if (throwable is CancellationException) throw throwable
            }

    override suspend fun leaveTyping(roomId: String): Resource<Unit> = call {
        dataSource.leaveTyping(roomId)
    }

    private suspend fun <T> call(block: suspend () -> T): Resource<T> = try {
        Resource.Success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Resource.Error(e.toAppError())
    }
}
