package com.aven.feature.chat

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aven.core.common.result.Resource
import com.aven.core.domain.repository.ConversationRepository
import com.aven.core.model.Conversation
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.launch

data class ChatListUiState(
    val loading: Boolean = true,
    val error: String? = null,
    val conversations: List<Conversation> = emptyList(),
    val query: String = ""
) {
    val visible: List<Conversation>
        get() = if (query.isBlank()) conversations else conversations.filter { conv ->
            conv.displayTitle.contains(query, ignoreCase = true)
        }
}

@HiltViewModel
class ChatListViewModel @Inject constructor(
    private val conversationRepository: ConversationRepository
) : ViewModel() {

    var uiState by mutableStateOf(ChatListUiState())
        private set

    init { load() }

    fun load() {
        viewModelScope.launch {
            uiState = uiState.copy(loading = true, error = null)
            uiState = when (val result = conversationRepository.getConversations(kind = "DM", limit = 100)) {
                is Resource.Success -> uiState.copy(loading = false, conversations = result.data)
                is Resource.Error -> uiState.copy(loading = false, error = result.error.message)
                Resource.Loading -> uiState
            }
        }
    }

    fun onQueryChange(value: String) {
        uiState = uiState.copy(query = value)
    }
}
