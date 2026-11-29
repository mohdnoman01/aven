package com.aven.core.domain.usecase.auth

import com.aven.core.common.result.Resource
import com.aven.core.domain.repository.AuthRepository
import javax.inject.Inject

class LogoutUseCase @Inject constructor(private val repository: AuthRepository) {
    suspend operator fun invoke(): Resource<Unit> {
        return repository.logout()
    }
}
