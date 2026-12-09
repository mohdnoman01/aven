package com.aven.feature.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aven.core.common.result.Resource
import com.aven.core.domain.usecase.room.GetJoinedRoomsUseCase
import com.aven.core.model.Room
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

@HiltViewModel
class JoinedRoomsViewModel @Inject constructor(
    private val getJoinedRoomsUseCase: GetJoinedRoomsUseCase
) : ViewModel() {

    var uiState = androidx.compose.runtime.mutableStateOf(JoinedRoomsUiState())
        private set

    init { load() }

    fun load() {
        viewModelScope.launch {
            getJoinedRoomsUseCase().collect { result ->
                uiState.value = when (result) {
                    is Resource.Loading -> uiState.value.copy(loading = true, error = null)
                    is Resource.Error -> uiState.value.copy(loading = false, error = result.error.message)
                    is Resource.Success -> uiState.value.copy(loading = false, error = null, rooms = result.data)
                }
            }
        }
    }
}

data class JoinedRoomsUiState(
    val loading: Boolean = true,
    val error: String? = null,
    val rooms: List<Room> = emptyList()
)
