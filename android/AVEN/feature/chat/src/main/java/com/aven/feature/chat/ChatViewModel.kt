package com.aven.feature.chat

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aven.core.common.result.Resource
import com.aven.core.domain.repository.AuthRepository
import com.aven.core.domain.usecase.message.GetMessagesUseCase
import com.aven.core.domain.usecase.message.SendMessageUseCase
import com.aven.core.model.Message
import com.aven.core.navigation.NavigationDestination
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.launch

data class ChatUiState(
    val messages: List<Message> = emptyList(),
    val currentUserId: String? = null,
    val draft: String = "",
    val isLoading: Boolean = true,
    val isSending: Boolean = false,
    val error: String? = null
)

@HiltViewModel
class ChatViewModel @Inject constructor(
    private val getMessagesUseCase: GetMessagesUseCase,
    private val sendMessageUseCase: SendMessageUseCase,
    private val authRepository: AuthRepository,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    val roomId: String = savedStateHandle
        .get<String>(NavigationDestination.ChatRoom.ARG_ROOM_ID)
        .orEmpty()
    val roomName: String = savedStateHandle
        .get<String>(NavigationDestination.ChatRoom.ARG_NAME)
        .orEmpty()
        .ifBlank { "Room" }

    var uiState by mutableStateOf(ChatUiState())
        private set

    init {
        loadMessages()
        viewModelScope.launch {
            authRepository.getCurrentUser().collect { user ->
                uiState = uiState.copy(currentUserId = user?.id)
            }
        }
    }

    fun loadMessages() {
        viewModelScope.launch {
            getMessagesUseCase(roomId).collect { result ->
                uiState = when (result) {
                    is Resource.Success -> uiState.copy(
                        messages = result.data,
                        isLoading = false,
                        error = null
                    )
                    is Resource.Error -> uiState.copy(isLoading = false, error = result.error.message)
                    Resource.Loading -> uiState.copy(isLoading = true, error = null)
                }
            }
        }
    }

    fun onDraftChange(value: String) {
        uiState = uiState.copy(draft = value, error = null)
    }

    fun sendMessage() {
        val content = uiState.draft.trim()
        if (content.isBlank() || uiState.isSending || roomId.isBlank()) return
        uiState = uiState.copy(isSending = true, error = null, draft = "")
        viewModelScope.launch {
            when (val result = sendMessageUseCase(roomId, content)) {
                is Resource.Success -> uiState = uiState.copy(
                    messages = (uiState.messages + result.data).distinctBy { it.id },
                    isSending = false
                )
                is Resource.Error -> uiState = uiState.copy(
                    draft = uiState.draft.ifBlank { content },
                    isSending = false,
                    error = result.error.message
                )
                Resource.Loading -> Unit
            }
        }
    }
}
