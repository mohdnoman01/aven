package com.aven.core.domain.usecase.room

import com.aven.core.common.result.Resource
import com.aven.core.domain.repository.RoomRepository
import com.aven.core.model.Room
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

class GetJoinedRoomsUseCase @Inject constructor(
    private val repository: RoomRepository
) {
    operator fun invoke(): Flow<Resource<List<Room>>> = repository.getJoinedRooms()
}
