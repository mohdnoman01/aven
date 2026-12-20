package com.aven.feature.community

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aven.core.common.result.Resource
import com.aven.core.domain.repository.RoomAdminRepository
import com.aven.core.model.RoomMember
import com.aven.core.model.RoomRole
import com.aven.core.model.RoomSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.launch

data class RoomInfoUiState(
    val summary: RoomSummary? = null,
    val members: List<RoomMember> = emptyList(),
    val myRole: RoomRole? = null,
    val isLoading: Boolean = true,
    val isLoadingMembers: Boolean = false,
    val actionInFlight: Boolean = false,
    val error: String? = null,
    val notice: String? = null
)

@HiltViewModel
class RoomInfoViewModel @Inject constructor(
    private val roomAdminRepository: RoomAdminRepository
) : ViewModel() {

    var uiState by mutableStateOf(RoomInfoUiState())
        private set

    private var roomId: String? = null

    fun load(id: String) {
        roomId = id
        viewModelScope.launch {
            uiState = uiState.copy(isLoading = true, error = null)
            when (val result = roomAdminRepository.getRoomSummary(id)) {
                is Resource.Success -> uiState = uiState.copy(
                    summary = result.data,
                    myRole = result.data?.myRole,
                    isLoading = false,
                    error = null
                )
                is Resource.Error -> uiState = uiState.copy(
                    isLoading = false,
                    error = result.error.message
                )
                Resource.Loading -> uiState = uiState.copy(isLoading = true)
            }
            loadMembers(id)
        }
    }

    fun loadMembers(id: String = roomId.orEmpty()) {
        if (id.isBlank()) return
        viewModelScope.launch {
            uiState = uiState.copy(isLoadingMembers = true)
            when (val result = roomAdminRepository.getRoomMembers(id)) {
                is Resource.Success -> uiState = uiState.copy(
                    members = result.data,
                    isLoadingMembers = false
                )
                is Resource.Error -> uiState = uiState.copy(
                    isLoadingMembers = false,
                    error = result.error.message
                )
                Resource.Loading -> uiState = uiState.copy(isLoadingMembers = true)
            }
        }
    }

    fun saveSettings(
        roomId: String,
        description: String?,
        tags: List<String>,
        rules: String?,
        onDone: (Boolean) -> Unit
    ) {
        runAction(onDone) {
            roomAdminRepository.updateRoomSettings(
                roomId = roomId,
                description = description,
                tags = tags,
                rules = rules,
                callsEnabled = null
            )
        }
    }

    fun setRole(roomId: String, userId: String, role: RoomRole) {
        runAction { roomAdminRepository.setMemberRole(roomId, userId, role) }
    }

    fun removeMember(roomId: String, userId: String) {
        runAction { roomAdminRepository.removeMember(roomId, userId) }
    }

    fun banMember(roomId: String, userId: String) {
        runAction { roomAdminRepository.banMember(roomId, userId) }
    }

    fun deleteMessage(messageId: String, onDone: (Boolean) -> Unit = {}) {
        runAction(onDone) { roomAdminRepository.deleteMessage(messageId) }
    }

    private fun runAction(onDone: (Boolean) -> Unit = {}, block: suspend () -> Resource<Unit>) {
        if (uiState.actionInFlight) {
            onDone(false)
            return
        }
        val id = roomId.orEmpty()
        viewModelScope.launch {
            uiState = uiState.copy(actionInFlight = true, error = null, notice = null)
            when (val result = block()) {
                is Resource.Success -> {
                    uiState = uiState.copy(actionInFlight = false, notice = "Saved.")
                    if (id.isNotBlank()) load(id)
                    onDone(true)
                }
                is Resource.Error -> {
                    uiState = uiState.copy(actionInFlight = false, error = result.error.message)
                    onDone(false)
                }
                Resource.Loading -> uiState = uiState.copy(actionInFlight = false)
            }
        }
    }
}
