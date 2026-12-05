package com.aven.core.data.repository

import com.aven.core.common.result.Resource
import com.aven.core.data.error.toAppError
import com.aven.core.data.mapper.toDomain
import com.aven.core.domain.repository.RoomRepository
import com.aven.core.model.Room
import com.aven.core.model.RoomType
import com.aven.core.network.supabase.SupabaseRoomDataSource
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class RoomRepositoryImpl @Inject constructor(
    private val dataSource: SupabaseRoomDataSource
) : RoomRepository {
    override fun getRooms(): Flow<Resource<List<Room>>> = flow {
        emit(Resource.Loading)
        emit(call { dataSource.getRooms().map { it.toDomain() } })
    }

    override fun getJoinedRooms(): Flow<Resource<List<Room>>> = flow {
        emit(Resource.Loading)
        emit(call { dataSource.getJoinedRooms().map { it.toDomain() } })
    }

    override suspend fun joinRoom(roomId: String): Resource<Unit> = call {
        dataSource.joinRoom(roomId)
    }

    override suspend fun createRoom(name: String, communityId: String, roomType: RoomType): Resource<String> = call {
        dataSource.createRoom(name, communityId, roomType.name)
    }

    private suspend fun <T> call(block: suspend () -> T): Resource<T> = try {
        Resource.Success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Resource.Error(e.toAppError())
    }
}
