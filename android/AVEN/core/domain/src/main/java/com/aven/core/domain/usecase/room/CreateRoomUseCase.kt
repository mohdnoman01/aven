package com.aven.core.domain.usecase.room

import com.aven.core.common.result.AppError
import com.aven.core.common.result.Resource
import com.aven.core.domain.repository.RoomRepository
import com.aven.core.model.RoomType
import javax.inject.Inject

class CreateRoomUseCase @Inject constructor(
    private val repository: RoomRepository
) {
    suspend operator fun invoke(
        name: String,
        communityId: String,
        roomType: RoomType = RoomType.TEXT
    ): Resource<String> {
        val trimmedName = name.trim()
        if (trimmedName.length !in 1..80) {
            return Resource.Error(AppError.ValidationError("Use a room name between 1 and 80 characters."))
        }
        if (!communityId.matches(Regex("^[a-z0-9_]{3,32}$"))) {
            return Resource.Error(AppError.ValidationError("Choose an interest for this room."))
        }
        return repository.createRoom(trimmedName, communityId, roomType)
    }
}
