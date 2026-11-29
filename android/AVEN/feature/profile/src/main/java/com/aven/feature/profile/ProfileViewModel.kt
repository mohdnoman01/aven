package com.aven.feature.profile

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aven.core.common.result.Resource
import com.aven.core.domain.repository.AuthRepository
import com.aven.core.domain.repository.ProfileRepository
import com.aven.core.model.User
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.launch

data class ProfileUiState(
    val user: User? = null,
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val error: String? = null,
    val notice: String? = null
)

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val repository: ProfileRepository,
    authRepository: AuthRepository
) : ViewModel() {

    var uiState by mutableStateOf(ProfileUiState())
        private set

    init {
        viewModelScope.launch {
            authRepository.getCurrentUser().collect { user ->
                if (user == null) {
                    uiState = ProfileUiState(isLoading = false)
                } else {
                    loadProfile()
                }
            }
        }
    }

    fun load() {
        viewModelScope.launch {
            loadProfile()
        }
    }

    private suspend fun loadProfile() {
        when (val result = repository.getProfile()) {
            is Resource.Success -> uiState = uiState.copy(
                user = result.data,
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

    fun saveUsername(value: String) {
        val username = value.trim()
        if (!USERNAME_REGEX.matches(username)) {
            uiState = uiState.copy(
                error = "Use 3-24 lowercase letters, numbers or underscores.",
                notice = null
            )
            return
        }
        save { repository.updateUsername(username) }
    }

    fun saveBio(value: String) {
        val bio = value.trim()
        if (bio.length > 160) {
            uiState = uiState.copy(error = "Keep your bio under 160 characters.", notice = null)
            return
        }
        save { repository.updateBio(bio) }
    }

    private fun save(update: suspend () -> Resource<Unit>) {
        viewModelScope.launch {
            uiState = uiState.copy(isSaving = true, error = null, notice = null)
            when (val result = update()) {
                is Resource.Success -> {
                    uiState = uiState.copy(isSaving = false, notice = "Saved.")
                    load()
                }
                is Resource.Error -> uiState = uiState.copy(
                    isSaving = false,
                    error = result.error.message
                )
                Resource.Loading -> Unit
            }
        }
    }

    private companion object {
        val USERNAME_REGEX = Regex("^[a-z0-9_]{3,24}$")
    }
}
