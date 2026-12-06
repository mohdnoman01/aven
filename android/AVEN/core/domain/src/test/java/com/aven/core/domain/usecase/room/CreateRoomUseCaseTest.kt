package com.aven.core.domain.usecase.room

import com.aven.core.common.result.AppError
import com.aven.core.common.result.Resource
import com.aven.core.domain.repository.RoomRepository
import com.aven.core.model.Room
import com.aven.core.model.RoomType
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CreateRoomUseCaseTest {

    private val repository = FakeRoomRepository()
    private val useCase = CreateRoomUseCase(repository)

    @Test
    fun `valid room delegates to repository`() = runBlocking {
        val result = useCase("  After hours  ", "design", RoomType.CALL)

        assertEquals(Resource.Success("room-1"), result)
        assertEquals(Triple("After hours", "design", RoomType.CALL), repository.created)
    }

    @Test
    fun `blank name is rejected before repository call`() = runBlocking {
        val result = useCase("   ", "design")

        assertTrue(result is Resource.Error)
        assertTrue((result as Resource.Error).error is AppError.ValidationError)
        assertEquals(null, repository.created)
    }

    @Test
    fun `invalid community is rejected before repository call`() = runBlocking {
        val result = useCase("After hours", "Design")

        assertTrue(result is Resource.Error)
        assertTrue((result as Resource.Error).error is AppError.ValidationError)
        assertEquals(null, repository.created)
    }

    private class FakeRoomRepository : RoomRepository {
        var created: Triple<String, String, RoomType>? = null

        override fun getRooms() = flowOf(Resource.Success(emptyList<Room>()))
        override fun getJoinedRooms() = flowOf(Resource.Success(emptyList<Room>()))
        override suspend fun joinRoom(roomId: String): Resource<Unit> = Resource.Success(Unit)

        override suspend fun createRoom(name: String, communityId: String, roomType: RoomType): Resource<String> {
            created = Triple(name, communityId, roomType)
            return Resource.Success("room-1")
        }
    }
}
