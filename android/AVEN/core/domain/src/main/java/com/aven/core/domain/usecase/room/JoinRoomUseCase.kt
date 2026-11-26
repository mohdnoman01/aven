package com.aven.core.domain.usecase.room

import com.aven.core.common.result.Resource
import com.aven.core.domain.repository.RoomRepository
import javax.inject.Inject

class JoinRoomUseCase @Inject constructor(
    private val repository: RoomRepository
) {
    suspend operator fun invoke(roomId: String): Resource<Unit> = repository.joinRoom(roomId)
}
