package com.aven.feature.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aven.core.common.result.Resource
import com.aven.core.domain.repository.FollowRepository
import com.aven.core.domain.repository.FriendRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class NotificationItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val kind: String,
    val actionId: String
)

data class NotificationsUiState(
    val items: List<NotificationItem> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null
)

@HiltViewModel
class NotificationsViewModel @Inject constructor(
    private val friendRepository: FriendRepository,
    private val followRepository: FollowRepository
) : ViewModel() {

    var uiState by mutableStateOf(NotificationsUiState())
        private set

    init { load() }

    fun load() {
        viewModelScope.launch {
            uiState = uiState.copy(isLoading = true, error = null)
            val friends = (friendRepository.getIncomingRequests().first { it !is Resource.Loading } as? Resource.Success)?.data.orEmpty()
            val pendingIds = if (com.aven.core.common.BuildConfig.FOLLOWS_ENABLED) {
                (followRepository.getPendingFollowerIds() as? Resource.Success)?.data.orEmpty()
            } else emptySet()
            val items = friends.map { f ->
                NotificationItem(
                    id = "friend-${f.friendshipId ?: f.user.id}",
                    title = f.user.username,
                    subtitle = "sent you a friend request",
                    kind = "friend",
                    actionId = f.friendshipId.orEmpty()
                )
            } + pendingIds.map { id ->
                NotificationItem(
                    id = "follow-$id",
                    title = "New follow request",
                    subtitle = "Someone wants to follow your private account.",
                    kind = "follow",
                    actionId = id
                )
            }
            uiState = NotificationsUiState(items = items, isLoading = false)
        }
    }

    fun accept(item: NotificationItem) {
        viewModelScope.launch {
            if (item.kind == "friend") friendRepository.acceptFriendRequest(item.actionId)
            else followRepository.respondToFollowRequest(item.actionId, accept = true)
            load()
        }
    }

    fun decline(item: NotificationItem) {
        viewModelScope.launch {
            if (item.kind == "friend") friendRepository.declineFriendRequest(item.actionId)
            else followRepository.respondToFollowRequest(item.actionId, accept = false)
            load()
        }
    }
}
