package com.aven.core.data.mapper

import com.aven.core.database.entity.MessageEntity
import com.aven.core.model.Message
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
    timestamp = createdAt
)
