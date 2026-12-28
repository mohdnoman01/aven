package com.aven.feature.chat

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aven.core.common.result.Resource
import com.aven.core.domain.repository.AuthRepository
import com.aven.core.domain.repository.FollowRepository
import com.aven.core.domain.repository.FriendRepository
import com.aven.core.model.Friend
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class FriendsUiState(
    val query: String = "",
    val results: List<Friend> = emptyList(),
    val friends: List<Friend> = emptyList(),
    val requests: List<Friend> = emptyList(),
    val outgoing: List<Friend> = emptyList(),
    val followingIds: Set<String> = emptySet(),
    val isLoading: Boolean = true,
    val isSearching: Boolean = false,
    val actionInFlight: Boolean = false,
    val error: String? = null,
    val actionError: String? = null
)

@HiltViewModel
class FriendsViewModel @Inject constructor(
    private val repository: FriendRepository,
    private val followRepository: FollowRepository,
    authRepository: AuthRepository
) : ViewModel() {

    var uiState by mutableStateOf(FriendsUiState())
        private set

    private var loadedUserId: String? = null
    private var hasLoaded = false
    private var searchJob: Job? = null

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
            uiState = uiState.copy(isLoading = true, error = null)
            when (val result = repository.getFriends().first { it !is Resource.Loading }) {
                is Resource.Success -> uiState = uiState.copy(friends = result.data)
                is Resource.Error -> uiState = uiState.copy(error = result.error.message)
                Resource.Loading -> Unit
            }
            when (val result = repository.getIncomingRequests().first { it !is Resource.Loading }) {
                is Resource.Success -> uiState = uiState.copy(requests = result.data)
                is Resource.Error -> uiState = uiState.copy(error = result.error.message)
                Resource.Loading -> Unit
            }
            when (val result = repository.getOutgoingRequests().first { it !is Resource.Loading }) {
                is Resource.Success -> uiState = uiState.copy(outgoing = result.data)
                is Resource.Error -> uiState = uiState.copy(error = result.error.message)
                Resource.Loading -> Unit
            }
            when (val result = followRepository.getFollowingIds()) {
                is Resource.Success -> uiState = uiState.copy(followingIds = result.data)
                is Resource.Error -> uiState = uiState.copy(error = uiState.error ?: result.error.message)
                Resource.Loading -> Unit
            }
            uiState = uiState.copy(isLoading = false)
        }
    }

    fun onQueryChange(value: String) {
        uiState = uiState.copy(query = value, error = null, actionError = null)
        val query = value.trim()
        searchJob?.cancel()
        if (query.length < 2) {
            uiState = uiState.copy(results = emptyList(), isSearching = false)
            return
        }
        searchJob = viewModelScope.launch {
            kotlinx.coroutines.delay(300) // debounce like Discovery (TODO 9)
            uiState = uiState.copy(isSearching = true, error = null)
            when (val result = repository.searchUsers(query)) {
                is Resource.Success -> if (uiState.query.trim() == query) uiState = uiState.copy(results = result.data, isSearching = false)
                is Resource.Error -> uiState = uiState.copy(results = emptyList(), isSearching = false, error = result.error.message)
                Resource.Loading -> Unit
            }
        }
    }

    fun sendRequest(friend: Friend) = act {
        repository.sendFriendRequest(friend.user.id)
    }

    fun acceptRequest(friend: Friend) {
        val friendshipId = friend.friendshipId ?: uiState.requests.firstOrNull { it.user.id == friend.user.id }?.friendshipId ?: return
        act { repository.acceptFriendRequest(friendshipId) }
    }

    fun declineRequest(friend: Friend) {
        val friendshipId = friend.friendshipId ?: uiState.requests.firstOrNull { it.user.id == friend.user.id }?.friendshipId ?: return
        act { repository.declineFriendRequest(friendshipId) }
    }

    fun toggleFollow(friend: Friend) {
        val targetId = friend.user.id
        val following = uiState.followingIds.contains(targetId)
        if (uiState.actionInFlight) return
        viewModelScope.launch {
            uiState = uiState.copy(actionInFlight = true, actionError = null)
            val result = if (following) followRepository.unfollow(targetId) else followRepository.follow(targetId)
            uiState = when (result) {
                is Resource.Success -> uiState.copy(
                    actionInFlight = false,
                    followingIds = if (following) uiState.followingIds - targetId else uiState.followingIds + targetId
                )
                is Resource.Error -> uiState.copy(actionInFlight = false, actionError = result.error.message)
                Resource.Loading -> uiState.copy(actionInFlight = false)
            }
        }
    }

    fun startChat(friend: Friend, onOpenChat: (String, String) -> Unit) {
        if (uiState.actionInFlight) return
        viewModelScope.launch {
            uiState = uiState.copy(actionInFlight = true, actionError = null)
            when (val result = repository.createDirectRoom(friend.user.id)) {
                is Resource.Success -> {
                    uiState = uiState.copy(actionInFlight = false)
                    onOpenChat(result.data, friend.user.username)
                }
                is Resource.Error -> uiState = uiState.copy(actionInFlight = false, actionError = result.error.message)
                Resource.Loading -> uiState = uiState.copy(actionInFlight = false)
            }
        }
    }

    private fun act(block: suspend () -> Resource<Unit>) {
        if (uiState.actionInFlight) return
        viewModelScope.launch {
            uiState = uiState.copy(actionInFlight = true, actionError = null)
            when (val result = block()) {
                is Resource.Success -> {
                    uiState = uiState.copy(actionInFlight = false)
                    load()
                }
                is Resource.Error -> uiState = uiState.copy(actionInFlight = false, actionError = result.error.message)
                Resource.Loading -> uiState = uiState.copy(actionInFlight = false)
            }
        }
    }
}
