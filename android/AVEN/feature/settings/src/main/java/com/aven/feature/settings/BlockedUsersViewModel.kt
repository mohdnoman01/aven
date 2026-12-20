package com.aven.feature.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aven.core.common.result.Resource
import com.aven.core.domain.repository.SafetyRepository
import com.aven.core.model.BlockedUser
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.launch

data class BlockedUsersUiState(
    val users: List<BlockedUser> = emptyList(),
    val isLoading: Boolean = true,
    val actionInFlight: Boolean = false,
    val error: String? = null
)

@HiltViewModel
class BlockedUsersViewModel @Inject constructor(
    private val safetyRepository: SafetyRepository
) : ViewModel() {

    var uiState by mutableStateOf(BlockedUsersUiState())
        private set

    fun load() {
        viewModelScope.launch {
            uiState = uiState.copy(isLoading = true, error = null)
            when (val result = safetyRepository.getBlockedUsers()) {
                is Resource.Success -> uiState = uiState.copy(
                    users = result.data,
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

    fun unblock(userId: String) {
        if (uiState.actionInFlight) return
        viewModelScope.launch {
            uiState = uiState.copy(actionInFlight = true, error = null)
            when (val result = safetyRepository.unblockUser(userId)) {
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
