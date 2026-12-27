package com.aven.feature.chat

import android.net.Uri
import com.aven.core.common.result.Resource
import com.aven.core.domain.repository.MessageRepository
import com.aven.core.domain.repository.SafetyRepository
import com.aven.core.model.Message
import com.aven.core.model.ViewLimit
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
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

    private class FakeRepo(initial: List<Message> = emptyList()) : MessageRepository {
        val sentTexts = mutableListOf<String>()
        val sentReplies = mutableListOf<String?>()
        val uploads = mutableListOf<String>()
        val mediaSends = mutableListOf<Pair<String, String?>>()
        val mediaPayloads = mutableListOf<String>()
        val mediaDurations = mutableListOf<Int?>()
        val edits = mutableListOf<Pair<String, String>>()
        val unsends = mutableListOf<String>()
        val messagesFlow = MutableStateFlow<Resource<List<Message>>>(Resource.Success(initial))
        var pageResult: Resource<List<Message>> = Resource.Success(emptyList())
        val pageCalls = mutableListOf<Triple<String, Long?, Int>>()
        override fun getMessages(roomId: String): Flow<Resource<List<Message>>> = messagesFlow
        override suspend fun getMessagePage(roomId: String, before: Long?, limit: Int): Resource<List<Message>> {
            pageCalls += Triple(roomId, before, limit)
            return pageResult
        }
        override suspend fun sendMessage(roomId: String, content: String, replyToMessageId: String?): Resource<Message> {
            sentTexts += content
            sentReplies += replyToMessageId
            return Resource.Success(Message(id = "m", roomId = roomId, senderId = "u", senderName = "u", content = content, replyToMessageId = replyToMessageId))
        }
        override suspend fun sendMediaMessage(roomId: String, messageType: String, body: String, mediaPath: String?, mediaMime: String?, mediaSizeBytes: Long?, mediaDurationMs: Int?, viewLimit: ViewLimit, payloadJson: String): Resource<Message> {
            mediaSends += messageType to mediaPath
            mediaPayloads += payloadJson
            mediaDurations += mediaDurationMs
            return Resource.Success(Message(id = "m2", roomId = roomId, senderId = "u", senderName = "u", content = body))
        }
        override suspend fun consumeMessageView(messageId: String): Resource<Boolean> = Resource.Success(true)
        override suspend fun uploadMessageMedia(path: String, bytes: ByteArray, contentType: String): Resource<String> {
            uploads += path
            return Resource.Success("https://signed")
        }
        override suspend fun markRoomSeen(roomId: String): Resource<Unit> = Resource.Success(Unit)
        override suspend fun markRoomRead(roomId: String, messageId: String): Resource<Unit> = Resource.Success(Unit)
        override suspend fun setMessageReaction(messageId: String, emoji: String?): Resource<Unit> = Resource.Success(Unit)
        override suspend fun getMessageReactions(messageIds: List<String>): Resource<Map<String, List<Pair<String, String>>>> = Resource.Success(emptyMap())
        override suspend fun getReceiptSummary(roomId: String, messageIds: List<String>): Resource<List<com.aven.core.model.MessageReceipt>> = Resource.Success(emptyList())
        override suspend fun getMessageViewers(messageId: String): Resource<List<com.aven.core.model.MessageViewer>> = Resource.Success(emptyList())
        override suspend fun editMessage(messageId: String, content: String): Resource<Message> { edits += messageId to content; return Resource.Success(Message(id = messageId, roomId = "r", senderId = "u", senderName = "u", content = content)) }
        override suspend fun unsendMessage(messageId: String): Resource<Message> { unsends += messageId; return Resource.Success(Message(id = messageId, roomId = "r", senderId = "u", senderName = "u", content = "", isDeleted = true)) }
    }

    private class FakeSafety : SafetyRepository {
        var blocked: List<com.aven.core.model.BlockedUser> = emptyList()
        override suspend fun blockUser(userId: String): Resource<Unit> = Resource.Success(Unit)
        override suspend fun unblockUser(userId: String): Resource<Unit> = Resource.Success(Unit)
        override suspend fun getBlockedUsers(): Resource<List<com.aven.core.model.BlockedUser>> = Resource.Success(blocked)
        override suspend fun reportContent(targetType: com.aven.core.model.ReportTargetType, targetId: String, reason: com.aven.core.model.ReportReason, details: String?): Resource<Unit> = Resource.Success(Unit)
        override suspend fun isBlockedBetween(a: String, b: String): Resource<Boolean> = Resource.Success(blocked.any { it.id == a || it.id == b })
    }

    private fun vm(repo: MessageRepository = FakeRepo(), safety: SafetyRepository = FakeSafety()) =
        ChatViewModel(repo, safety, io.mockk.mockk())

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

    private fun message(id: Int) = Message(
        id = "m$id",
        roomId = "room-1",
        senderId = "u2",
        senderName = "other",
        content = "c$id",
        timestamp = id * 1000L
    )

    private fun window(range: IntRange) = range.map { message(it) }

    @Test
    fun `loadOlder merges deduped page and exhausts on short page`() {
        val repo = FakeRepo(initial = window(51..150))
        repo.pageResult = Resource.Success(window(26..50) + message(51))
        val vm = vm(repo)
        vm.bindRoom("room-1", "Room", "u1")
        assertEquals(100, vm.uiState.value.messages.size)
        assertTrue(vm.uiState.value.hasMoreOlder)

        vm.loadOlder()

        assertEquals(listOf(Triple("room-1", 51_000L, ChatViewModel.OLDER_PAGE_SIZE)), repo.pageCalls)
        assertEquals(125, vm.uiState.value.messages.size)
        assertEquals("m150", vm.uiState.value.messages.first().id)
        assertEquals("m26", vm.uiState.value.messages.last().id)
        assertTrue(!vm.uiState.value.hasMoreOlder)

        vm.loadOlder()
        assertEquals(1, repo.pageCalls.size)
    }

    @Test
    fun `loadOlder is a no-op for a small initial window`() {
        val repo = FakeRepo(initial = window(1..3))
        val vm = vm(repo)
        vm.bindRoom("room-1", "Room", "u1")
        assertTrue(!vm.uiState.value.hasMoreOlder)

        vm.loadOlder()

        assertTrue(repo.pageCalls.isEmpty())
        assertEquals(3, vm.uiState.value.messages.size)
    }

    @Test
    fun `realtime update keeps loaded older messages`() {
        val initial = window(51..150)
        val repo = FakeRepo(initial = initial)
        repo.pageResult = Resource.Success(window(26..50))
        val vm = vm(repo)
        vm.bindRoom("room-1", "Room", "u1")
        vm.loadOlder()
        assertEquals(125, vm.uiState.value.messages.size)

        repo.messagesFlow.value = Resource.Success(initial + message(151))

        assertEquals(126, vm.uiState.value.messages.size)
        assertEquals("m151", vm.uiState.value.messages.first().id)
        assertEquals("m26", vm.uiState.value.messages.last().id)
    }

    @Test
    fun `empty room has no older pages`() {
        val repo = FakeRepo()
        val vm = vm(repo)
        vm.bindRoom("room-1", "Room", "u1")

        vm.loadOlder()

        assertTrue(repo.pageCalls.isEmpty())
        assertTrue(!vm.uiState.value.hasMoreOlder)
    }

    @Test
    fun `unsend delegates`() {
        val repo = FakeRepo()
        val vm = vm(repo)
        vm.bindRoom("room-1", "Room", "u1")
        vm.unsendMessage(ChatMessage("m1", "old", null, true, 1L))
        assertEquals(listOf("m1"), repo.unsends)
    }

    @Test
    fun `photo upload path follows room-user-file contract`() {
        val repo = FakeRepo()
        val vm = vm(repo)
        vm.bindRoom("room-1", "Room", "u1")
        vm.addImages(listOf(uri("content://img/1")), maxItems = 10)
        vm.sendMessage(now = 1_000L, readBytes = { byteArrayOf(1) }, mimeType = { "image/jpeg" })
        assertEquals(1, repo.uploads.size)
        val path = repo.uploads.single()
        assertTrue("path must be room/user/file, was: $path", path.startsWith("room-1/u1/"))
        assertTrue("path must end .jpeg/.jpg, was: $path", path.endsWith(".jpeg") || path.endsWith(".jpg"))
        assertEquals(listOf("PHOTO" to path), repo.mediaSends)
    }

    @Test
    fun `sticker send delegates with glyph payload`() {
        val repo = FakeRepo()
        val vm = vm(repo)
        vm.bindRoom("room-1", "Room", "u1")
        vm.sendSticker("wave", "WAVEGLYPH")
        assertEquals(listOf("STICKER" to null), repo.mediaSends)
        // org.json must not be touched on the JVM path: assert on the raw string.
        assertTrue(repo.mediaPayloads.single().contains("WAVEGLYPH"))
        assertTrue(repo.mediaPayloads.single().contains("wave"))
    }

    @Test
    fun `voice note uploads then sends AUDIO with duration`() {
        val repo = FakeRepo()
        val vm = vm(repo)
        vm.bindRoom("room-1", "Room", "u1")
        var done: Boolean? = null
        vm.sendVoiceNote(byteArrayOf(1, 2, 3), 12_000) { done = it }
        assertEquals(true, done)
        assertEquals(1, repo.uploads.size)
        assertTrue(repo.uploads.single().startsWith("room-1/u1/"))
        assertTrue(repo.uploads.single().endsWith(".m4a"))
        assertEquals(listOf("AUDIO" to repo.uploads.single()), repo.mediaSends)
        assertEquals(listOf(12_000), repo.mediaDurations)
    }
}
