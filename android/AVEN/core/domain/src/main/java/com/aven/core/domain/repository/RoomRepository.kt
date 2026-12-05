package com.aven.core.domain.repository

import com.aven.core.common.result.Resource
import com.aven.core.model.Room
import com.aven.core.model.RoomType
import kotlinx.coroutines.flow.Flow

interface RoomRepository {
    fun getRooms(): Flow<Resource<List<Room>>>
    fun getJoinedRooms(): Flow<Resource<List<Room>>>
    suspend fun joinRoom(roomId: String): Resource<Unit>
    suspend fun createRoom(name: String, communityId: String, roomType: RoomType = RoomType.TEXT): Resource<String>
}
