package com.aven.core.domain.usecase.auth

import com.aven.core.domain.model.AuthState
import com.aven.core.domain.repository.AuthRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

class ObserveAuthStateUseCase @Inject constructor(private val repository: AuthRepository) {
    operator fun invoke(): Flow<AuthState> = repository.authState
}
