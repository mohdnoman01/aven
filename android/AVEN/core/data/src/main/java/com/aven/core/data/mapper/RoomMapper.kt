package com.aven.core.data.mapper

import com.aven.core.model.Room
import com.aven.core.model.RoomType
import com.aven.core.network.supabase.SupabaseRoom

fun SupabaseRoom.toDomain(): Room = Room(
    id = id,
    communityId = communityId,
    name = name,
    type = runCatching { RoomType.valueOf(type) }.getOrDefault(RoomType.TEXT),
    isDirect = isDirect,
    lastActivityAt = lastActivityAt,
    lastMessagePreview = lastMessagePreview
)
