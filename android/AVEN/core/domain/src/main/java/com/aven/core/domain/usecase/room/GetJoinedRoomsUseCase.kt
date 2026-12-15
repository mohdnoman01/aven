package com.aven.core.domain.usecase.room

import com.aven.core.common.result.Resource
import com.aven.core.domain.repository.RoomRepository
import com.aven.core.model.Room
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class GetJoinedRoomsUseCase @Inject constructor(
    private val repository: RoomRepository
) {
    operator fun invoke(): Flow<Resource<List<Room>>> = repository.getJoinedRooms().map { result ->
        when (result) {
            is Resource.Success -> {
                val general = result.data.firstOrNull { it.name.equals("General", ignoreCase = true) && it.communityId != "dm" }
                val rest = result.data.filterNot { it.id == general?.id }
                Resource.Success(listOfNotNull(general) + rest)
            }
            else -> result
        }
    }
}
