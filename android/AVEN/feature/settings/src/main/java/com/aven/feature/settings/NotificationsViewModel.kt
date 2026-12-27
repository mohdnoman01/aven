package com.aven.feature.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aven.core.common.result.Resource
import com.aven.core.domain.repository.FriendRepository
import com.aven.core.domain.repository.NotificationRepository
import com.aven.core.model.AppNotification
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.launch

data class NotificationsUiState(
    val items: List<AppNotification> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null,
    val loadingMore: Boolean = false,
    val hasMore: Boolean = true
) {
    val unreadCount: Int get() = items.count { !it.isRead }
}

@HiltViewModel
class NotificationsViewModel @Inject constructor(
    private val notificationRepository: NotificationRepository,
    private val friendRepository: FriendRepository
) : ViewModel() {

    var uiState by mutableStateOf(NotificationsUiState())
        private set

    init { load() }

    fun load() {
        viewModelScope.launch {
            uiState = uiState.copy(isLoading = true, error = null)
            uiState = when (val result = notificationRepository.getNotifications(limit = PAGE_SIZE)) {
                is Resource.Success -> NotificationsUiState(
                    items = result.data,
                    isLoading = false,
                    hasMore = result.data.size >= PAGE_SIZE
                )
                is Resource.Error -> uiState.copy(isLoading = false, error = result.error.message)
                Resource.Loading -> uiState
            }
        }
    }

    fun loadMore() {
        val state = uiState
        if (state.loadingMore || !state.hasMore || state.items.isEmpty()) return
        val beforeIso = Instant.ofEpochMilli(state.items.last().createdAt).toString()
        viewModelScope.launch {
            uiState = state.copy(loadingMore = true)
            when (val result = notificationRepository.getNotifications(PAGE_SIZE, beforeIso)) {
                is Resource.Success -> uiState = uiState.copy(
                    loadingMore = false,
                    items = (state.items + result.data).distinctBy { it.id },
                    hasMore = result.data.size >= PAGE_SIZE
                )
                is Resource.Error -> uiState = state.copy(loadingMore = false, error = result.error.message)
                Resource.Loading -> uiState = state.copy(loadingMore = false)
            }
        }
    }

    fun markRead(item: AppNotification) {
        if (item.isRead) return
        uiState = uiState.copy(items = uiState.items.map {
            if (it.id == item.id) it.copy(isRead = true) else it
        })
        viewModelScope.launch { notificationRepository.markRead(item.id) }
    }

    fun markAllRead() {
        uiState = uiState.copy(items = uiState.items.map { it.copy(isRead = true) })
        viewModelScope.launch { notificationRepository.markAllRead() }
    }

    fun acceptFriendRequest(item: AppNotification) {
        val friendshipId = item.entityId ?: return
        viewModelScope.launch {
            friendRepository.acceptFriendRequest(friendshipId)
            markRead(item)
            load()
        }
    }

    fun declineFriendRequest(item: AppNotification) {
        val friendshipId = item.entityId ?: return
        viewModelScope.launch {
            friendRepository.declineFriendRequest(friendshipId)
            markRead(item)
            load()
        }
    }

    companion object {
        const val PAGE_SIZE = 50
    }
}
