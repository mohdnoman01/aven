package com.aven.feature.discovery

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aven.core.common.result.Resource
import com.aven.core.domain.repository.FollowRepository
import com.aven.core.domain.repository.GlobalSearchResult
import com.aven.core.domain.repository.SearchRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class DiscoveryUiState(
    val query: String = "",
    val isLoading: Boolean = false,
    val result: GlobalSearchResult = GlobalSearchResult(),
    val followingIds: Set<String> = emptySet(),
    val notice: String? = null,
    val error: String? = null
)

@HiltViewModel
class DiscoveryViewModel @Inject constructor(
    private val repository: SearchRepository,
    private val followRepository: FollowRepository
) : ViewModel() {
    var uiState by mutableStateOf(DiscoveryUiState())
        private set
    private var searchJob: Job? = null

    fun onQueryChange(value: String) {
        uiState = uiState.copy(query = value, error = null, notice = null)
        searchJob?.cancel()
        val q = value.trim()
        if (q.length < 2) {
            uiState = uiState.copy(isLoading = false, result = GlobalSearchResult())
            return
        }
        searchJob = viewModelScope.launch {
            delay(300)
            uiState = uiState.copy(isLoading = true)
            when (val res = repository.search(q)) {
                is Resource.Success -> {
                    val following = (followRepository.getFollowingIds() as? Resource.Success)?.data ?: emptySet()
                    uiState = uiState.copy(isLoading = false, result = res.data, followingIds = following, error = null)
                }
                is Resource.Error -> uiState = uiState.copy(isLoading = false, error = res.error.message)
                Resource.Loading -> Unit
            }
        }
    }

    fun toggleFollow(userId: String) {
        val following = userId in uiState.followingIds
        viewModelScope.launch {
            val res = if (following) followRepository.unfollow(userId) else followRepository.follow(userId)
            when (res) {
                is Resource.Success -> uiState = uiState.copy(
                    followingIds = if (following) uiState.followingIds - userId else uiState.followingIds + userId,
                    notice = if (following) "Unfollowed." else "Following."
                )
                is Resource.Error -> uiState = uiState.copy(error = res.error.message)
                Resource.Loading -> Unit
            }
        }
    }

    fun joinCommunity(communityId: String) {
        viewModelScope.launch {
            when (val res = repository.joinCommunity(communityId)) {
                is Resource.Success -> uiState = uiState.copy(notice = "Joined community.")
                is Resource.Error -> uiState = uiState.copy(error = res.error.message)
                Resource.Loading -> Unit
            }
        }
    }
}
