package com.aven.core.data.repository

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
}
