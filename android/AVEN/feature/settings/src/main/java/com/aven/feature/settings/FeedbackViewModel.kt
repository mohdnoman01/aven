package com.aven.feature.settings

import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aven.core.common.result.Resource
import com.aven.core.domain.repository.FeedbackRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.launch

data class FeedbackUiState(
    val message: String = "",
    val isSending: Boolean = false,
    val error: String? = null,
    val sent: Boolean = false
)

@HiltViewModel
class FeedbackViewModel @Inject constructor(
    private val repository: FeedbackRepository
) : ViewModel() {

    var uiState by mutableStateOf(FeedbackUiState())
        private set

    fun onMessageChange(value: String) {
        uiState = uiState.copy(message = value.take(2000), error = null, sent = false)
    }

    fun submit(appVersion: String) {
        val message = uiState.message.trim()
        if (message.length < 5) {
            uiState = uiState.copy(error = "Please add a bit more detail (at least 5 characters).")
            return
        }
        viewModelScope.launch {
            uiState = uiState.copy(isSending = true, error = null, sent = false)
            val result = repository.submitFeedback(
                message = message,
                appVersion = appVersion,
                androidVersion = "Android ${Build.VERSION.RELEASE ?: Build.VERSION.SDK_INT}",
                device = listOf(Build.MANUFACTURER, Build.MODEL).filter { it.isNotBlank() }.joinToString(" ")
            )
            uiState = when (result) {
                is Resource.Success -> FeedbackUiState(sent = true)
                is Resource.Error -> uiState.copy(isSending = false, error = result.error.message)
                Resource.Loading -> uiState.copy(isSending = true)
            }
        }
    }
}
