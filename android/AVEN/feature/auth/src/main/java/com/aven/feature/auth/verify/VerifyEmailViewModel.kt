package com.aven.feature.auth.verify

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aven.core.common.result.Resource
import com.aven.core.domain.usecase.auth.ResendVerificationEmailUseCase
import com.aven.core.domain.usecase.auth.VerifyEmailUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.launch

data class VerifyEmailUiState(
    val email: String = "",
    val code: String = "",
    val isLoading: Boolean = false,
    val isResending: Boolean = false,
    val error: String? = null,
    val message: String? = null
)

@HiltViewModel
class VerifyEmailViewModel @Inject constructor(
    private val verifyEmailUseCase: VerifyEmailUseCase,
    private val resendVerificationEmailUseCase: ResendVerificationEmailUseCase
) : ViewModel() {

    var uiState by mutableStateOf(VerifyEmailUiState())
        private set

    fun setEmail(email: String) {
        if (uiState.email.isBlank()) {
            uiState = uiState.copy(email = email)
        }
    }

    fun onCodeChange(code: String) {
        uiState = uiState.copy(
            code = code.filter(Char::isDigit).take(6),
            error = null,
            message = null
        )
    }

    fun verify() {
        if (uiState.isLoading || uiState.isResending) return
        uiState = uiState.copy(isLoading = true, error = null, message = null)
        viewModelScope.launch {
            when (val result = verifyEmailUseCase(uiState.email, uiState.code)) {
                is Resource.Success -> uiState = uiState.copy(isLoading = false)
                is Resource.Error -> uiState = uiState.copy(
                    isLoading = false,
                    error = result.error.message
                )
                Resource.Loading -> Unit
            }
        }
    }

    fun resend() {
        if (uiState.isResending || uiState.isLoading || uiState.email.isBlank()) return
        uiState = uiState.copy(isResending = true, error = null, message = null)
        viewModelScope.launch {
            when (val result = resendVerificationEmailUseCase(uiState.email)) {
                is Resource.Success -> uiState = uiState.copy(
                    isResending = false,
                    message = "A new code is on its way."
                )
                is Resource.Error -> uiState = uiState.copy(
                    isResending = false,
                    error = result.error.message
                )
                Resource.Loading -> Unit
            }
        }
    }
}
