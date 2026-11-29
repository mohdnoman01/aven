package com.aven.feature.chat

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aven.core.common.result.Resource
import com.aven.core.domain.repository.AuthRepository
import com.aven.core.domain.repository.FriendRepository
import com.aven.core.model.Friend
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.launch

data class FriendsUiState(
    val query: String = "",
    val results: List<Friend> = emptyList(),
    val friends: List<Friend> = emptyList(),
    val requests: List<Friend> = emptyList(),
    val outgoing: List<Friend> = emptyList(),
    val isLoading: Boolean = true,
    val isSearching: Boolean = false,
    val error: String? = null,
    val actionError: String? = null
)

@HiltViewModel
class FriendsViewModel @Inject constructor(
    private val repository: FriendRepository,
    authRepository: AuthRepository
) : ViewModel() {

    var uiState by mutableStateOf(FriendsUiState())
        private set

    private var loadedUserId: String? = null
    private var hasLoaded = false

    init {
        viewModelScope.launch {
            authRepository.getCurrentUser().collect { user ->
                if (!hasLoaded || loadedUserId != user?.id) {
                    hasLoaded = true
                    loadedUserId = user?.id
                    uiState = FriendsUiState()
                    load()
                }
            }
        }
    }

    fun load() {
        viewModelScope.launch {
            repository.getFriends().collect { result ->
                uiState = when (result) {
                    is Resource.Success -> uiState.copy(
                        friends = result.data,
                        isLoading = false,
                        error = null
                    )
                    is Resource.Error -> uiState.copy(isLoading = false, error = result.error.message)
                    Resource.Loading -> uiState.copy(isLoading = true)
                }
            }
        }
        viewModelScope.launch {
            repository.getIncomingRequests().collect { result ->
                uiState = when (result) {
                    is Resource.Success -> uiState.copy(requests = result.data)
                    is Resource.Error -> uiState.copy(error = result.error.message)
                    Resource.Loading -> uiState
                }
            }
        }
        viewModelScope.launch {
            repository.getOutgoingRequests().collect { result ->
                uiState = when (result) {
                    is Resource.Success -> uiState.copy(outgoing = result.data)
                    is Resource.Error -> uiState.copy(error = result.error.message)
                    Resource.Loading -> uiState
                }
            }
        }
    }

    fun onQueryChange(value: String) {
        uiState = uiState.copy(query = value, error = null, actionError = null)
        val query = value.trim()
        if (query.length < 2) {
            uiState = uiState.copy(results = emptyList(), isSearching = false)
            return
        }
        viewModelScope.launch {
            uiState = uiState.copy(isSearching = true, error = null)
            when (val result = repository.searchUsers(query)) {
                is Resource.Success -> uiState = uiState.copy(
                    results = result.data,
                    isSearching = false
                )
                is Resource.Error -> uiState = uiState.copy(
                    results = emptyList(),
                    isSearching = false,
                    error = result.error.message
                )
                Resource.Loading -> Unit
            }
        }
    }

    fun sendRequest(friend: Friend) = act {
        repository.sendFriendRequest(friend.user.id)
    }

    fun acceptRequest(friend: Friend) {
        val friendshipId = friend.friendshipId ?: return
        act { repository.acceptFriendRequest(friendshipId) }
    }

    fun declineRequest(friend: Friend) {
        val friendshipId = friend.friendshipId ?: return
        act { repository.declineFriendRequest(friendshipId) }
    }

    fun startChat(friend: Friend, onOpenChat: (String, String) -> Unit) {
        viewModelScope.launch {
            when (val result = repository.createDirectRoom(friend.user.id)) {
                is Resource.Success -> onOpenChat(result.data, friend.user.username)
                is Resource.Error -> uiState = uiState.copy(actionError = result.error.message)
                Resource.Loading -> Unit
            }
        }
    }

    private fun act(block: suspend () -> Resource<Unit>) {
        viewModelScope.launch {
            when (val result = block()) {
                is Resource.Success -> {
                    uiState = uiState.copy(actionError = null)
                    load()
                }
                is Resource.Error -> uiState = uiState.copy(actionError = result.error.message)
                Resource.Loading -> Unit
            }
        }
    }
}
