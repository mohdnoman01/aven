package com.aven.feature.chat

import androidx.lifecycle.SavedStateHandle
import com.aven.core.common.result.AppError
import com.aven.core.common.result.Resource
import com.aven.core.domain.repository.AuthRepository
import com.aven.core.domain.usecase.message.GetMessagesUseCase
import com.aven.core.domain.usecase.message.SendMessageUseCase
import com.aven.core.model.Message
import com.aven.core.model.User
import com.aven.core.navigation.NavigationDestination
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModelTest {

    private val getMessagesUseCase = mockk<GetMessagesUseCase>()
    private val sendMessageUseCase = mockk<SendMessageUseCase>()
    private val authRepository = mockk<AuthRepository>()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        every { authRepository.getCurrentUser() } returns flowOf(null)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun savedStateHandle() = SavedStateHandle(
        mapOf(
            NavigationDestination.ChatRoom.ARG_ROOM_ID to "room-1",
            NavigationDestination.ChatRoom.ARG_NAME to "General"
        )
    )

    @Test
    fun `messages from the use case are exposed to the screen`() = runTest {
        val message = Message("m1", "room-1", "u1", "Alice", null, "Hello", 1000L)
        every { getMessagesUseCase("room-1") } returns flowOf(Resource.Success(listOf(message)))

        val viewModel = ChatViewModel(getMessagesUseCase, sendMessageUseCase, authRepository, savedStateHandle())

        assertEquals("General", viewModel.roomName)
        assertEquals(listOf(message), viewModel.uiState.messages)
    }

    @Test
    fun `current user id is exposed for message alignment`() = runTest {
        every { authRepository.getCurrentUser() } returns flowOf(
            User("me", "noman", "noman@example.com")
        )
        every { getMessagesUseCase("room-1") } returns flowOf(Resource.Success(emptyList()))

        val viewModel = ChatViewModel(getMessagesUseCase, sendMessageUseCase, authRepository, savedStateHandle())

        assertEquals("me", viewModel.uiState.currentUserId)
    }

    @Test
    fun `sending appends the message and clears the draft`() = runTest {
        val sent = Message("m2", "room-1", "u2", "Bob", null, "Hi", 2000L)
        every { getMessagesUseCase("room-1") } returns flowOf(Resource.Success(emptyList()))
        coEvery { sendMessageUseCase("room-1", "Hi") } returns Resource.Success(sent)
        val viewModel = ChatViewModel(getMessagesUseCase, sendMessageUseCase, authRepository, savedStateHandle())

        viewModel.onDraftChange("Hi")
        viewModel.sendMessage()
        advanceUntilIdle()

        assertEquals("", viewModel.uiState.draft)
        assertEquals(listOf(sent), viewModel.uiState.messages)
        assertEquals(false, viewModel.uiState.isSending)
    }

    @Test
    fun `failed send restores the draft`() = runTest {
        every { getMessagesUseCase("room-1") } returns flowOf(Resource.Success(emptyList()))
        coEvery { sendMessageUseCase("room-1", "Hi") } returns Resource.Error(AppError.NetworkError())
        val viewModel = ChatViewModel(getMessagesUseCase, sendMessageUseCase, authRepository, savedStateHandle())

        viewModel.onDraftChange("Hi")
        viewModel.sendMessage()
        advanceUntilIdle()

        assertEquals("Hi", viewModel.uiState.draft)
        assertEquals(true, viewModel.uiState.error != null)
        assertEquals(false, viewModel.uiState.isSending)
    }
}
