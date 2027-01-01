package com.aven.core.domain.usecase.auth

import com.aven.core.common.result.AppError
import com.aven.core.common.result.Resource
import com.aven.core.domain.repository.AuthRepository
import com.aven.core.domain.validation.AuthValidator
import com.aven.core.model.User
import javax.inject.Inject

class LoginUseCase @Inject constructor(private val repository: AuthRepository) {
    suspend operator fun invoke(identifier: String, pass: String): Resource<User> {
        AuthValidator.identifierError(identifier)?.let {
            return Resource.Error(AppError.ValidationError(it))
        }
        AuthValidator.passwordError(pass)?.let {
            return Resource.Error(AppError.ValidationError(it))
        }
        val trimmed = identifier.trim()
        val normalized = when {
            trimmed.contains('@') -> trimmed
            else -> AuthValidator.normalizePhone(trimmed) ?: trimmed.lowercase()
        }
        return repository.login(normalized, pass)
    }
}
