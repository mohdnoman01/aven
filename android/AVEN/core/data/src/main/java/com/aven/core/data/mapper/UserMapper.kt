package com.aven.core.data.mapper

import com.aven.core.database.entity.UserEntity
import com.aven.core.model.User

fun UserEntity.toDomain(): User = User(
    id = id,
    username = username,
    email = email,
    avatarUrl = avatarUrl,
    isOnline = isOnline
)

fun User.toEntity(): UserEntity = UserEntity(
    id = id,
    username = username,
    email = email,
    avatarUrl = avatarUrl,
    isOnline = isOnline
)
