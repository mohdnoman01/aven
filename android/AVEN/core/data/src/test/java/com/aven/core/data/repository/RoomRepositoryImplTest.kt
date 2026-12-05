package com.aven.core.data.repository

import com.aven.core.common.result.AppError
import com.aven.core.common.result.Resource
import com.aven.core.model.Room
import com.aven.core.model.RoomType
import com.aven.core.network.supabase.SupabaseRoom
import com.aven.core.network.supabase.SupabaseRoomDataSource
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomRepositoryImplTest {

    private val dataSource = mockk<SupabaseRoomDataSource>()
    private val repository = RoomRepositoryImpl(dataSource)

    @Test
    fun `get rooms maps remote rows to domain rooms`() = runTest {
        coEvery { dataSource.getRooms() } returns listOf(
            SupabaseRoom(
                id = "room-1",
                communityId = "community-1",
                name = "General",
                type = "TEXT"
            )
        )

        val result = repository.getRooms().drop(1).first()

        assertEquals(
            Resource.Success(
                listOf(
                    Room(
                        id = "room-1",
                        communityId = "community-1",
                        name = "General",
                        type = RoomType.TEXT
                    )
                )
            ),
            result
        )
    }

    @Test
    fun `join room delegates to the data source`() = runTest {
        coEvery { dataSource.joinRoom("room-1") } returns Unit

        val result = repository.joinRoom("room-1")

        assertEquals(Resource.Success(Unit), result)
        coVerify(exactly = 1) { dataSource.joinRoom("room-1") }
    }

    @Test
    fun `create room delegates to the data source`() = runTest {
        coEvery { dataSource.createRoom("After hours", "design", "CALL") } returns "room-2"

        val result = repository.createRoom("After hours", "design", RoomType.CALL)

        assertEquals(Resource.Success("room-2"), result)
        coVerify(exactly = 1) { dataSource.createRoom("After hours", "design", "CALL") }
    }

    @Test
    fun `create room maps data source failures`() = runTest {
        coEvery { dataSource.createRoom("After hours", "design", "TEXT") } throws IllegalStateException("boom")

        val result = repository.createRoom("After hours", "design", RoomType.TEXT)

        assertTrue(result is Resource.Error)
        assertTrue((result as Resource.Error).error is AppError.UnknownError)
    }
}
