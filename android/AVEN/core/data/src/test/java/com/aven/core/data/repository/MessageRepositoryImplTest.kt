package com.aven.core.data.repository

import com.aven.core.common.result.AppError
import com.aven.core.common.result.Resource
import com.aven.core.model.Message
import com.aven.core.network.supabase.SupabaseMessage
import com.aven.core.network.supabase.SupabaseNetworkException
import com.aven.core.network.supabase.SupabaseRoomDataSource
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MessageRepositoryImplTest {

    private val dataSource = mockk<SupabaseRoomDataSource>()
    private val storageDataSource = mockk<com.aven.core.network.supabase.SupabaseStorageDataSource>(relaxed = true)
    private val repository = MessageRepositoryImpl(dataSource, storageDataSource)

    @Test
    fun `get messages maps remote rows to domain messages`() = runTest {
        every { dataSource.observeMessages("room-1") } returns flowOf(
            listOf(
                SupabaseMessage(
                    id = "m1",
                    roomId = "room-1",
                    senderId = "u1",
                    senderName = "Alice",
                    senderAvatarUrl = null,
                    body = "Hello",
                    createdAt = 1000L
                )
            )
        )

        val result = repository.getMessages("room-1").drop(1).first()

        assertEquals(
            Resource.Success(
                listOf(
                    Message(
                        id = "m1",
                        roomId = "room-1",
                        senderId = "u1",
                        senderName = "Alice",
                        senderAvatarUrl = null,
                        content = "Hello",
                        timestamp = 1000L
                    )
                )
            ),
            result
        )
    }

    @Test
    fun `send message delegates to the data source and maps the row`() = runTest {
        coEvery { dataSource.sendMessage("room-1", "Hi") } returns SupabaseMessage(
            id = "m2",
            roomId = "room-1",
            senderId = "u2",
            senderName = "Bob",
            senderAvatarUrl = "avatar-url",
            body = "Hi",
            createdAt = 2000L
        )

        val result = repository.sendMessage("room-1", "Hi")

        assertEquals(
            Resource.Success(
                Message(
                    id = "m2",
                    roomId = "room-1",
                    senderId = "u2",
                    senderName = "Bob",
                    senderAvatarUrl = "avatar-url",
                    content = "Hi",
                    timestamp = 2000L
                )
            ),
            result
        )
        coVerify(exactly = 1) { dataSource.sendMessage("room-1", "Hi") }
    }

    @Test
    fun `network failures become resource errors`() = runTest {
        coEvery { dataSource.sendMessage("room-1", "Hi") } throws SupabaseNetworkException("down")

        val result = repository.sendMessage("room-1", "Hi")

        assertTrue(result is Resource.Error)
        assertTrue((result as Resource.Error).error is AppError.NetworkError)
    }
}
