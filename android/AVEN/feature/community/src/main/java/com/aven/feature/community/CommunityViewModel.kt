package com.aven.feature.community

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aven.core.common.result.Resource
import com.aven.core.domain.usecase.room.GetRoomsUseCase
import com.aven.core.domain.usecase.room.JoinRoomUseCase
import com.aven.core.model.Room
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.launch

data class CommunityUiState(
    val rooms: List<Room> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null,
    val joiningRoomId: String? = null
)

@HiltViewModel
class CommunityViewModel @Inject constructor(
    private val getRoomsUseCase: GetRoomsUseCase,
    private val joinRoomUseCase: JoinRoomUseCase
) : ViewModel() {

    var uiState by mutableStateOf(CommunityUiState())
        private set

    init {
        loadRooms()
    }

    fun loadRooms() {
        viewModelScope.launch {
            getRoomsUseCase().collect { result ->
                uiState = when (result) {
                    is Resource.Success -> uiState.copy(
                        rooms = result.data,
                        isLoading = false,
                        error = null
                    )
                    is Resource.Error -> uiState.copy(isLoading = false, error = result.error.message)
                    Resource.Loading -> uiState.copy(isLoading = true, error = null)
                }
            }
        }
    }

    fun joinRoom(roomId: String, onJoined: () -> Unit) {
        if (uiState.joiningRoomId != null) return
        uiState = uiState.copy(joiningRoomId = roomId, error = null)
        viewModelScope.launch {
            when (val result = joinRoomUseCase(roomId)) {
                is Resource.Success -> {
                    uiState = uiState.copy(joiningRoomId = null)
                    onJoined()
                }
                is Resource.Error -> uiState = uiState.copy(
                    joiningRoomId = null,
                    error = result.error.message
                )
                Resource.Loading -> Unit
            }
        }
    }
}
