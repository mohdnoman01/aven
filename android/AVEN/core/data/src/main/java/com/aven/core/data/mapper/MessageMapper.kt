package com.aven.core.data.mapper

import com.aven.core.database.entity.MessageEntity
import com.aven.core.model.Message
import com.aven.core.model.MessageType
import com.aven.core.model.ViewLimit
import com.aven.core.network.supabase.SupabaseMessage

fun MessageEntity.toDomain(): Message = Message(
    id = id,
    roomId = roomId,
    senderId = senderId,
    senderName = senderName,
    senderAvatarUrl = senderAvatarUrl,
    content = content,
    timestamp = timestamp
)

fun Message.toEntity(): MessageEntity = MessageEntity(
    id = id,
    roomId = roomId,
    senderId = senderId,
    senderName = senderName,
    senderAvatarUrl = senderAvatarUrl,
    content = content,
    timestamp = timestamp
)

fun SupabaseMessage.toDomain(): Message = Message(
    id = id,
    roomId = roomId,
    senderId = senderId,
    senderName = senderName,
    senderAvatarUrl = senderAvatarUrl,
    content = body,
    timestamp = createdAt,
    type = runCatching { MessageType.valueOf(type.uppercase()) }.getOrDefault(MessageType.TEXT),
    mediaUrl = mediaPath,
    mediaMime = mediaMime,
    mediaDurationMs = mediaDurationMs,
    viewLimit = ViewLimit.fromValue(viewLimit),
    myViewCount = myViewCount,
    payloadJson = payloadJson,
    replyToMessageId = replyToMessageId,
    editedAt = editedAt,
    isDeleted = deletedAt != null
)
