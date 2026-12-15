package com.aven.core.data.mapper

import com.aven.core.model.Friend
import com.aven.core.model.FriendshipStatus
import com.aven.core.model.User
import com.aven.core.network.supabase.SupabaseFriend

fun SupabaseFriend.toDomain(): Friend = Friend(
    user = User(id = id, username = username, email = "", bio = bio, avatarUrl = avatarUrl),
    friendshipId = friendshipId,
    status = status?.let { runCatching { FriendshipStatus.valueOf(it) }.getOrNull() },
    incoming = incoming
)
