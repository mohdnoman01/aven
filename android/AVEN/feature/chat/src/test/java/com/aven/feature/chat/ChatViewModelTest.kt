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
        override fun getMessages(roomId: String): Flow<Resource<List<Message>>> = flowOf(Resource.Success(emptyList()))
        override suspend fun sendMessage(roomId: String, content: String): Resource<Message> = Resource.Success(Message(id = "m", roomId = roomId, senderId = "u", senderName = "u", content = content))
        override suspend fun sendMediaMessage(roomId: String, messageType: String, body: String, mediaPath: String?, mediaMime: String?, mediaSizeBytes: Long?, mediaDurationMs: Int?, viewLimit: ViewLimit, payloadJson: String): Resource<Message> = Resource.Success(Message(id = "m2", roomId = roomId, senderId = "u", senderName = "u", content = body))
        override suspend fun consumeMessageView(messageId: String): Resource<Boolean> = Resource.Success(true)
        override suspend fun uploadMessageMedia(path: String, bytes: ByteArray, contentType: String): Resource<String> = Resource.Success("https://signed")
    }

    private fun vm() = ChatViewModel(FakeRepo())

    @Test
    fun `blank text is not sent`() {
        val vm = vm()
        val before = vm.uiState.value.messages.size
        vm.onDraftChange("   ")
        vm.sendMessage(now = 1_000L)
        assertEquals(before, vm.uiState.value.messages.size)
    }

    @Test
    fun `text only sends one message`() {
        val vm = vm()
        val before = vm.uiState.value.messages.size
        vm.onDraftChange("hello")
        vm.sendMessage(now = 1_000L)
        val state = vm.uiState.value
        assertEquals(before + 1, state.messages.size)
        assertEquals("hello", state.messages.first().text)
        assertEquals(null, state.messages.first().imageUri)
        assertTrue(state.messages.first().isMine)
    }

    @Test
    fun `images plus caption send images then caption`() {
        val vm = vm()
        val img1 = uri("content://img/1")
        val img2 = uri("content://img/2")
        vm.addImages(listOf(img1, img2), maxItems = 10)
        vm.onDraftChange("caption")
        vm.sendMessage(now = 1_000L)
        val newest = vm.uiState.value.messages.take(3)
        assertEquals("caption", newest[0].text)
        assertEquals(null, newest[0].imageUri)
        assertEquals(null, newest[1].text)
        assertEquals(img2, newest[1].imageUri)
        assertEquals(null, newest[2].text)
        assertEquals(img1, newest[2].imageUri)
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
    fun `send clears text and selection`() {
        val vm = vm()
        vm.addImages(listOf(uri("content://img/1")), maxItems = 10)
        vm.onDraftChange("caption")
        vm.sendMessage(now = 1_000L)
        val state = vm.uiState.value
        assertEquals("", state.draft)
        assertTrue(state.selectedImageUris.isEmpty())
    }
}
