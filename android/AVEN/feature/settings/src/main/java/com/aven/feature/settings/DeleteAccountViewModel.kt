package com.aven.feature.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aven.core.common.result.Resource
import com.aven.core.domain.repository.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.launch

data class DeleteAccountUiState(
    val isDeleting: Boolean = false,
    val deleted: Boolean = false,
    val error: String? = null
)

@HiltViewModel
class DeleteAccountViewModel @Inject constructor(
    private val authRepository: AuthRepository
) : ViewModel() {

    var uiState by mutableStateOf(DeleteAccountUiState())
        private set

    fun delete() {
        if (uiState.isDeleting || uiState.deleted) return
        viewModelScope.launch {
            uiState = uiState.copy(isDeleting = true, error = null)
            when (val result = authRepository.deleteAccount()) {
                is Resource.Success -> uiState = DeleteAccountUiState(deleted = true)
                is Resource.Error -> uiState = uiState.copy(
                    isDeleting = false,
                    error = result.error.message
                )
                Resource.Loading -> Unit
            }
        }
    }
}
