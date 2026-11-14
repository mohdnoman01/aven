package com.aven.feature.auth.reset

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aven.core.common.result.Resource
import com.aven.core.domain.usecase.auth.RequestPasswordResetUseCase
import com.aven.core.domain.usecase.auth.ResetPasswordUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.launch

data class ResetPasswordUiState(
    val email: String = "",
    val code: String = "",
    val newPassword: String = "",
    val confirmPassword: String = "",
    val codeSent: Boolean = false,
    val isLoading: Boolean = false,
    val error: String? = null,
    val message: String? = null,
    val isReset: Boolean = false
)

@HiltViewModel
class ResetPasswordViewModel @Inject constructor(
    private val requestPasswordResetUseCase: RequestPasswordResetUseCase,
    private val resetPasswordUseCase: ResetPasswordUseCase
) : ViewModel() {

    var uiState by mutableStateOf(ResetPasswordUiState())
        private set

    fun setEmail(email: String) {
        if (uiState.email.isBlank()) {
            uiState = uiState.copy(email = email)
        }
    }

    fun onEmailChange(email: String) {
        uiState = uiState.copy(email = email, error = null)
    }

    fun onCodeChange(code: String) {
        uiState = uiState.copy(code = code.filter(Char::isDigit).take(6), error = null)
    }

    fun onNewPasswordChange(password: String) {
        uiState = uiState.copy(newPassword = password, error = null)
    }

    fun onConfirmPasswordChange(password: String) {
        uiState = uiState.copy(confirmPassword = password, error = null)
    }

    fun sendCode() {
        if (uiState.isLoading) return
        viewModelScope.launch {
            uiState = uiState.copy(isLoading = true, error = null, message = null)
            when (val result = requestPasswordResetUseCase(uiState.email)) {
                is Resource.Success -> uiState = uiState.copy(
                    isLoading = false,
                    codeSent = true,
                    message = "If that email exists, a reset code is on its way."
                )
                is Resource.Error -> uiState = uiState.copy(
                    isLoading = false,
                    error = result.error.message
                )
                Resource.Loading -> Unit
            }
        }
    }

    fun reset() {
        if (uiState.isLoading) return
        if (uiState.newPassword != uiState.confirmPassword) {
            uiState = uiState.copy(error = "Passwords do not match.")
            return
        }
        viewModelScope.launch {
            uiState = uiState.copy(isLoading = true, error = null)
            when (val result = resetPasswordUseCase(
                email = uiState.email,
                code = uiState.code,
                newPassword = uiState.newPassword
            )) {
                is Resource.Success -> uiState = uiState.copy(isLoading = false, isReset = true)
                is Resource.Error -> uiState = uiState.copy(
                    isLoading = false,
                    error = result.error.message
                )
                Resource.Loading -> Unit
            }
        }
    }
}
