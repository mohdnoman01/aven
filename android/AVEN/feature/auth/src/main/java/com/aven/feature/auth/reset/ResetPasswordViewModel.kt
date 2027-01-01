package com.aven.feature.auth.reset

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aven.core.common.result.Resource
import com.aven.core.domain.usecase.auth.RequestPasswordResetUseCase
import com.aven.core.domain.usecase.auth.RequestPhonePasswordResetUseCase
import com.aven.core.domain.usecase.auth.ResetPasswordUseCase
import com.aven.core.domain.usecase.auth.ResetPhonePasswordUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.launch

data class ResetPasswordUiState(
    /** Email address or phone number, depending on the account type. */
    val identifier: String = "",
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
    private val resetPasswordUseCase: ResetPasswordUseCase,
    private val requestPhonePasswordResetUseCase: RequestPhonePasswordResetUseCase,
    private val resetPhonePasswordUseCase: ResetPhonePasswordUseCase
) : ViewModel() {

    var uiState by mutableStateOf(ResetPasswordUiState())
        private set

    fun setIdentifier(identifier: String) {
        if (uiState.identifier.isBlank()) {
            uiState = uiState.copy(identifier = identifier)
        }
    }

    fun onIdentifierChange(identifier: String) {
        uiState = uiState.copy(identifier = identifier, error = null)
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
        uiState = uiState.copy(isLoading = true, error = null, message = null)
        viewModelScope.launch {
            val isEmail = uiState.identifier.contains('@')
            val result = if (isEmail) {
                requestPasswordResetUseCase(uiState.identifier)
            } else {
                requestPhonePasswordResetUseCase(uiState.identifier)
            }
            when (result) {
                is Resource.Success -> uiState = uiState.copy(
                    isLoading = false,
                    codeSent = true,
                    message = if (isEmail) {
                        "If that email exists, a reset code is on its way."
                    } else {
                        "If that number exists, a reset code is on its way."
                    }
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
        uiState = uiState.copy(isLoading = true, error = null)
        viewModelScope.launch {
            val result = if (uiState.identifier.contains('@')) {
                resetPasswordUseCase(
                    email = uiState.identifier,
                    code = uiState.code,
                    newPassword = uiState.newPassword
                )
            } else {
                resetPhonePasswordUseCase(
                    phone = uiState.identifier,
                    code = uiState.code,
                    newPassword = uiState.newPassword
                )
            }
            when (result) {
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
