package com.aven.feature.chat

import android.net.Uri
import com.aven.core.common.result.Resource
import com.aven.core.domain.repository.MessageRepository
import com.aven.core.model.Message
import com.aven.core.model.ViewLimit
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModelTest {

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun uri(value: String): Uri = mockk<Uri>().also { every { it.toString() } returns value }

    private class FakeRepo : MessageRepository {
        val sentTexts = mutableListOf<String>()
        val sentReplies = mutableListOf<String?>()
        val uploads = mutableListOf<String>()
        val edits = mutableListOf<Pair<String, String>>()
        val unsends = mutableListOf<String>()
        override fun getMessages(roomId: String): Flow<Resource<List<Message>>> = flowOf(Resource.Success(emptyList()))
        override suspend fun sendMessage(roomId: String, content: String, replyToMessageId: String?): Resource<Message> {
            sentTexts += content
            sentReplies += replyToMessageId
            return Resource.Success(Message(id = "m", roomId = roomId, senderId = "u", senderName = "u", content = content, replyToMessageId = replyToMessageId))
        }
        override suspend fun sendMediaMessage(roomId: String, messageType: String, body: String, mediaPath: String?, mediaMime: String?, mediaSizeBytes: Long?, mediaDurationMs: Int?, viewLimit: ViewLimit, payloadJson: String): Resource<Message> = Resource.Success(Message(id = "m2", roomId = roomId, senderId = "u", senderName = "u", content = body))
        override suspend fun consumeMessageView(messageId: String): Resource<Boolean> = Resource.Success(true)
        override suspend fun uploadMessageMedia(path: String, bytes: ByteArray, contentType: String): Resource<String> {
            uploads += path
            return Resource.Success("https://signed")
        }
        override suspend fun editMessage(messageId: String, content: String): Resource<Message> { edits += messageId to content; return Resource.Success(Message(id = messageId, roomId = "r", senderId = "u", senderName = "u", content = content)) }
        override suspend fun unsendMessage(messageId: String): Resource<Message> { unsends += messageId; return Resource.Success(Message(id = messageId, roomId = "r", senderId = "u", senderName = "u", content = "", isDeleted = true)) }
    }

    private fun vm(repo: MessageRepository = FakeRepo()) = ChatViewModel(repo)

    @Test
    fun `blank text is not sent`() {
        val vm = vm()
        val before = vm.uiState.value.messages.size
        vm.onDraftChange("   ")
        vm.sendMessage(now = 1_000L)
        assertEquals(before, vm.uiState.value.messages.size)
    }

    @Test
    fun `no room blocks text send with message`() {
        val vm = vm()
        vm.onDraftChange("hello")
        vm.sendMessage(now = 1_000L)
        assertEquals("Open a room to start chatting.", vm.uiState.value.error)
        assertTrue(vm.uiState.value.messages.isEmpty())
    }

    @Test
    fun `no room blocks image send with message`() {
        val vm = vm()
        vm.addImages(listOf(uri("content://img/1")), maxItems = 10)
        vm.sendMessage(now = 1_000L)
        assertEquals("Open a room to start chatting.", vm.uiState.value.error)
    }

    @Test
    fun `room text send delegates and clears draft`() {
        val repo = FakeRepo()
        val vm = vm(repo)
        vm.bindRoom("room-1", "Room", "u1")
        vm.onDraftChange("hello")
        vm.sendMessage(now = 1_000L)
        assertEquals(listOf("hello"), repo.sentTexts)
        assertEquals("", vm.uiState.value.draft)
        assertEquals(null, vm.uiState.value.error)
    }

    @Test
    fun `remove image works`() {
        val vm = vm()
        val img1 = uri("content://img/1")
        val img2 = uri("content://img/2")
        vm.addImages(listOf(img1, img2), maxItems = 10)
        vm.removeImage(img1)
        assertEquals(listOf(img2), vm.uiState.value.selectedImageUris)
    }

    @Test
    fun `11th image is rejected`() {
        val vm = vm()
        val images = (1..11).map { uri("content://img/$it") }
        vm.addImages(images, maxItems = 10)
        assertEquals(10, vm.uiState.value.selectedImageUris.size)
        assertEquals("You can send up to 10 photos at a time", vm.uiState.value.selectionHint)
    }

    @Test
    fun `room image send uploads and clears selection`() {
        val repo = FakeRepo()
        val vm = vm(repo)
        vm.bindRoom("room-1", "Room", "u1")
        vm.addImages(listOf(uri("content://img/1")), maxItems = 10)
        vm.onDraftChange("cap")
        vm.sendMessage(now = 1_000L, readBytes = { byteArrayOf(1, 2, 3) }, mimeType = { "image/jpeg" })
        assertEquals(1, repo.uploads.size)
        assertEquals(listOf("cap"), repo.sentTexts)
        assertEquals("", vm.uiState.value.draft)
        assertTrue(vm.uiState.value.selectedImageUris.isEmpty())
    }

    @Test
    fun `reply send passes reply id and clears reply`() {
        val repo = FakeRepo()
        val vm = vm(repo)
        vm.bindRoom("room-1", "Room", "u1")
        vm.startReply(ChatMessage("m1", "hi", null, false, 1L, senderName = "other"))
        vm.onDraftChange("yo")
        vm.sendMessage(now = 1_000L)
        assertEquals(listOf("m1"), repo.sentReplies)
        assertEquals(null, vm.uiState.value.replyingTo)
    }

    @Test
    fun `edit send delegates and clears edit state`() {
        val repo = FakeRepo()
        val vm = vm(repo)
        vm.bindRoom("room-1", "Room", "u1")
        vm.startEdit(ChatMessage("m1", "old", null, true, 1L))
        vm.onDraftChange("new")
        vm.sendMessage(now = 1_000L)
        assertEquals(listOf("m1" to "new"), repo.edits)
        assertEquals("", vm.uiState.value.draft)
        assertEquals(null, vm.uiState.value.editingMessageId)
    }

    @Test
    fun `unsend delegates`() {
        val repo = FakeRepo()
        val vm = vm(repo)
        vm.bindRoom("room-1", "Room", "u1")
        vm.unsendMessage(ChatMessage("m1", "old", null, true, 1L))
        assertEquals(listOf("m1"), repo.unsends)
    }
}
