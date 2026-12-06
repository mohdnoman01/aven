package com.aven.core.data.repository

import com.aven.core.common.result.AppError
import com.aven.core.common.result.Resource
import com.aven.core.model.Message
import com.aven.core.model.MessageType
import com.aven.core.model.ViewLimit
import com.aven.core.network.supabase.SupabaseMessage
import com.aven.core.network.supabase.SupabaseNetworkException
import com.aven.core.network.supabase.SupabaseRoomDataSource
import com.aven.core.network.supabase.SupabaseStorageDataSource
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
    private val storageDataSource = mockk<SupabaseStorageDataSource>(relaxed = true)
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
    fun `get messages resolves storage path to signed url`() = runTest {
        every { dataSource.observeMessages("room-1") } returns flowOf(
            listOf(
                SupabaseMessage(
                    id = "m1",
                    roomId = "room-1",
                    senderId = "u1",
                    senderName = "Alice",
                    senderAvatarUrl = null,
                    body = "",
                    createdAt = 1000L,
                    type = "PHOTO",
                    mediaPath = "room-1/photo.jpg",
                    viewLimit = 1
                )
            )
        )
        coEvery { storageDataSource.signedUrl("room-1/photo.jpg") } returns "https://signed/photo.jpg"

        val result = repository.getMessages("room-1").drop(1).first() as Resource.Success

        assertEquals("https://signed/photo.jpg", result.data.single().mediaUrl)
        assertEquals(MessageType.PHOTO, result.data.single().type)
        assertEquals(ViewLimit.ONCE, result.data.single().viewLimit)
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
    fun `send media message delegates with mapped payload`() = runTest {
        coEvery {
            dataSource.sendMediaMessage(
                roomId = "room-1",
                messageType = "PHOTO",
                body = "cap",
                mediaPath = "room-1/p.jpg",
                mediaMime = "image/jpeg",
                mediaSizeBytes = 12L,
                mediaDurationMs = null,
                viewLimit = 2,
                payload = any()
            )
        } returns SupabaseMessage(
            id = "m3",
            roomId = "room-1",
            senderId = "u1",
            senderName = "Alice",
            senderAvatarUrl = null,
            body = "cap",
            createdAt = 3000L,
            type = "PHOTO",
            mediaPath = "room-1/p.jpg",
            mediaMime = "image/jpeg",
            viewLimit = 2
        )

        val result = repository.sendMediaMessage(
            roomId = "room-1",
            messageType = "PHOTO",
            body = "cap",
            mediaPath = "room-1/p.jpg",
            mediaMime = "image/jpeg",
            mediaSizeBytes = 12L,
            mediaDurationMs = null,
            viewLimit = ViewLimit.TWICE,
            payloadJson = """{"caption":"cap"}"""
        ) as Resource.Success

        assertEquals(MessageType.PHOTO, result.data.type)
        assertEquals(ViewLimit.TWICE, result.data.viewLimit)
        assertEquals("room-1/p.jpg", result.data.mediaUrl)
    }

    @Test
    fun `consume message view delegates to data source`() = runTest {
        coEvery { dataSource.consumeMessageView("m1") } returns true

        val result = repository.consumeMessageView("m1")

        assertEquals(Resource.Success(true), result)
        coVerify(exactly = 1) { dataSource.consumeMessageView("m1") }
    }

    @Test
    fun `upload message media delegates to storage`() = runTest {
        coEvery { storageDataSource.uploadMessageMedia("room-1/a.jpg", any(), "image/jpeg") } returns "https://signed/a.jpg"

        val result = repository.uploadMessageMedia("room-1/a.jpg", byteArrayOf(1, 2), "image/jpeg")

        assertEquals(Resource.Success("https://signed/a.jpg"), result)
    }

    @Test
    fun `network failures become resource errors`() = runTest {
        coEvery { dataSource.sendMessage("room-1", "Hi") } throws SupabaseNetworkException("down")

        val result = repository.sendMessage("room-1", "Hi")

        assertTrue(result is Resource.Error)
        assertTrue((result as Resource.Error).error is AppError.NetworkError)
    }
}
