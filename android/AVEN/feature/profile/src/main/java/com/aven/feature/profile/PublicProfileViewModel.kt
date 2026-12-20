package com.aven.feature.profile

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aven.core.common.result.Resource
import com.aven.core.domain.repository.FollowRepository
import com.aven.core.domain.repository.FriendRepository
import com.aven.core.domain.repository.ProfileRepository
import com.aven.core.domain.repository.SafetyRepository
import com.aven.core.model.PublicProfile
import com.aven.core.model.ReportReason
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.launch

data class PublicProfileUiState(
    val profile: PublicProfile? = null,
    val isLoading: Boolean = true,
    val actionInFlight: Boolean = false,
    val error: String? = null,
    val notice: String? = null,
    val openChatRoomId: String? = null
)

@HiltViewModel
class PublicProfileViewModel @Inject constructor(
    private val profileRepository: ProfileRepository,
    private val followRepository: FollowRepository,
    private val friendRepository: FriendRepository,
    private val safetyRepository: SafetyRepository,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    // Matches NavigationDestination.PublicProfile.ARG_USER_ID ("userId").
    private val userId: String = savedStateHandle.get<String>("userId").orEmpty()

    var uiState by mutableStateOf(PublicProfileUiState())
        private set

    init { load() }

    fun load() {
        viewModelScope.launch {
            uiState = uiState.copy(isLoading = true, error = null)
            when (val result = profileRepository.getPublicProfile(userId)) {
                is Resource.Success -> uiState = uiState.copy(
                    profile = result.data,
                    isLoading = false,
                    error = null
                )
                is Resource.Error -> uiState = uiState.copy(
                    isLoading = false,
                    error = result.error.message
                )
                Resource.Loading -> uiState = uiState.copy(isLoading = true)
            }
        }
    }

    fun onFollowClick() {
        val profile = uiState.profile ?: return
        if (uiState.actionInFlight) return
        val unfollow = profile.followState == "following" || profile.followState == "requested"
        runAction {
            if (unfollow) followRepository.unfollow(profile.id) else followRepository.follow(profile.id)
        }
    }

    fun onFriendClick() {
        val profile = uiState.profile ?: return
        if (uiState.actionInFlight) return
        when (profile.friendshipState) {
            "none" -> runAction { friendRepository.sendFriendRequest(profile.id) }
            "incoming_pending" -> profile.friendshipId?.let { id ->
                runAction { friendRepository.acceptFriendRequest(id) }
            }
            else -> Unit
        }
    }

    fun onDeclineFriendClick() {
        val profile = uiState.profile ?: return
        if (uiState.actionInFlight) return
        val id = profile.friendshipId ?: return
        runAction { friendRepository.declineFriendRequest(id) }
    }

    fun onMessageClick() {
        if (uiState.actionInFlight) return
        viewModelScope.launch {
            uiState = uiState.copy(actionInFlight = true, error = null)
            when (val result = friendRepository.createDirectRoom(userId)) {
                is Resource.Success -> uiState = uiState.copy(
                    actionInFlight = false,
                    openChatRoomId = result.data
                )
                is Resource.Error -> uiState = uiState.copy(
                    actionInFlight = false,
                    error = result.error.message
                )
                Resource.Loading -> uiState = uiState.copy(actionInFlight = false)
            }
        }
    }

    fun onBlockClick(onDone: () -> Unit) {
        if (uiState.actionInFlight) return
        viewModelScope.launch {
            uiState = uiState.copy(actionInFlight = true, error = null, notice = null)
            when (val result = safetyRepository.blockUser(userId)) {
                is Resource.Success -> {
                    uiState = uiState.copy(
                        actionInFlight = false,
                        profile = null,
                        notice = "Blocked."
                    )
                    onDone()
                }
                is Resource.Error -> {
                    uiState = uiState.copy(actionInFlight = false, error = result.error.message)
                    onDone()
                }
                Resource.Loading -> uiState = uiState.copy(actionInFlight = false)
            }
        }
    }

    fun onReportClick(reasonCode: String, details: String?, onDone: () -> Unit) {
        if (uiState.actionInFlight) return
        val reason = runCatching { ReportReason.valueOf(reasonCode) }.getOrDefault(ReportReason.OTHER)
        viewModelScope.launch {
            uiState = uiState.copy(actionInFlight = true, error = null, notice = null)
            when (val result = safetyRepository.reportContent(
                com.aven.core.model.ReportTargetType.USER,
                userId,
                reason,
                details
            )) {
                is Resource.Success -> {
                    uiState = uiState.copy(actionInFlight = false, notice = "Report sent. Thank you.")
                    onDone()
                }
                is Resource.Error -> {
                    uiState = uiState.copy(actionInFlight = false, error = result.error.message)
                    onDone()
                }
                Resource.Loading -> uiState = uiState.copy(actionInFlight = false)
            }
        }
    }

    fun consumeChatEvent() {
        uiState = uiState.copy(openChatRoomId = null)
    }

    private fun runAction(block: suspend () -> Resource<Unit>) {
        viewModelScope.launch {
            uiState = uiState.copy(actionInFlight = true, error = null)
            when (val result = block()) {
                is Resource.Success -> {
                    uiState = uiState.copy(actionInFlight = false)
                    load()
                }
                is Resource.Error -> uiState = uiState.copy(
                    actionInFlight = false,
                    error = result.error.message
                )
                Resource.Loading -> uiState = uiState.copy(actionInFlight = false)
            }
        }
    }
}
