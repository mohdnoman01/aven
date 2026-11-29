package com.aven.app

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aven.core.domain.model.AuthState
import com.aven.core.domain.usecase.auth.LogoutUseCase
import com.aven.core.domain.usecase.auth.ObserveAuthStateUseCase
import com.aven.core.domain.usecase.auth.RetrySessionRestoreUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class AppViewModel @Inject constructor(
    @ApplicationContext context: Context,
    observeAuthStateUseCase: ObserveAuthStateUseCase,
    private val logoutUseCase: LogoutUseCase,
    private val retrySessionRestoreUseCase: RetrySessionRestoreUseCase
) : ViewModel() {

    private val onboardingPreferences = context.getSharedPreferences(
        "aven_onboarding",
        Context.MODE_PRIVATE
    )

    private val _hasSeenWelcome = MutableStateFlow(
        onboardingPreferences.getBoolean(KEY_WELCOME_SEEN, false)
    )
    val hasSeenWelcome: StateFlow<Boolean> = _hasSeenWelcome.asStateFlow()

    val authState: StateFlow<AuthState> = observeAuthStateUseCase()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AuthState.Loading)

    fun completeWelcome() {
        onboardingPreferences.edit().putBoolean(KEY_WELCOME_SEEN, true).apply()
        _hasSeenWelcome.value = true
    }

    fun logout() {
        viewModelScope.launch {
            logoutUseCase()
        }
    }

    fun retrySessionRestore() {
        viewModelScope.launch {
            retrySessionRestoreUseCase()
        }
    }

    private companion object {
        const val KEY_WELCOME_SEEN = "welcome_seen"
    }
}
