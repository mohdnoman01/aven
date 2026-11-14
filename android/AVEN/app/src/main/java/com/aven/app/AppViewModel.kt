package com.aven.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aven.core.domain.model.AuthState
import com.aven.core.domain.usecase.auth.LogoutUseCase
import com.aven.core.domain.usecase.auth.ObserveAuthStateUseCase
import com.aven.core.domain.usecase.auth.RetrySessionRestoreUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class AppViewModel @Inject constructor(
    observeAuthStateUseCase: ObserveAuthStateUseCase,
    private val logoutUseCase: LogoutUseCase,
    private val retrySessionRestoreUseCase: RetrySessionRestoreUseCase
) : ViewModel() {

    val authState: StateFlow<AuthState> = observeAuthStateUseCase()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AuthState.Loading)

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
}
