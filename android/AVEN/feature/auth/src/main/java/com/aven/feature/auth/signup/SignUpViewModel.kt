package com.aven.feature.auth.signup

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aven.core.common.result.Resource
import com.aven.core.domain.usecase.auth.SignUpUseCase
import com.aven.core.domain.usecase.auth.SignUpWithPhoneUseCase
import com.aven.core.domain.validation.AuthValidator
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.launch

data class SignUpUiState(
    val username: String = "",
    val email: String = "",
    val phone: String = "",
    /** Phone-first by default; email signup stays as the fallback path. */
    val useEmail: Boolean = false,
    val password: String = "",
    val confirmPassword: String = "",
    val isLoading: Boolean = false,
    val error: String? = null,
    val registeredEmail: String? = null,
    val registeredPhone: String? = null
)

@HiltViewModel
class SignUpViewModel @Inject constructor(
    private val signUpUseCase: SignUpUseCase,
    private val signUpWithPhoneUseCase: SignUpWithPhoneUseCase
) : ViewModel() {

    var uiState by mutableStateOf(SignUpUiState())
        private set

    fun onUsernameChange(username: String) {
        uiState = uiState.copy(username = username, error = null)
    }

    fun onEmailChange(email: String) {
        uiState = uiState.copy(email = email, error = null)
    }

    fun onPhoneChange(phone: String) {
        uiState = uiState.copy(phone = phone, error = null)
    }

    fun setUseEmail(useEmail: Boolean) {
        uiState = uiState.copy(useEmail = useEmail, error = null)
    }

    fun onPasswordChange(password: String) {
        uiState = uiState.copy(password = password, error = null)
    }

    fun onConfirmPasswordChange(password: String) {
        uiState = uiState.copy(confirmPassword = password, error = null)
    }

    fun signUp() {
        if (uiState.isLoading) return
        if (uiState.password != uiState.confirmPassword) {
            uiState = uiState.copy(error = "Passwords do not match.")
            return
        }
        uiState = uiState.copy(isLoading = true, error = null)
        viewModelScope.launch {
            if (uiState.useEmail) {
                when (val result = signUpUseCase(
                    email = uiState.email,
                    pass = uiState.password,
                    username = uiState.username
                )) {
                    is Resource.Success -> uiState = uiState.copy(
                        isLoading = false,
                        registeredEmail = uiState.email.trim()
                    )
                    is Resource.Error -> uiState = uiState.copy(
                        isLoading = false,
                        error = result.error.message
                    )
                    Resource.Loading -> Unit
                }
            } else {
                when (val result = signUpWithPhoneUseCase(
                    phone = uiState.phone,
                    pass = uiState.password,
                    username = uiState.username
                )) {
                    is Resource.Success -> uiState = uiState.copy(
                        isLoading = false,
                        registeredPhone = AuthValidator.normalizePhone(uiState.phone)
                    )
                    is Resource.Error -> uiState = uiState.copy(
                        isLoading = false,
                        error = result.error.message
                    )
                    Resource.Loading -> Unit
                }
            }
        }
    }
}
