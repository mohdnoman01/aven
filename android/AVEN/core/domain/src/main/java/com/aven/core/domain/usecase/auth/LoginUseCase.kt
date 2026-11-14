package com.aven.core.domain.usecase.auth

import com.aven.core.common.result.AppError
import com.aven.core.common.result.Resource
import com.aven.core.domain.repository.AuthRepository
import com.aven.core.domain.validation.AuthValidator
import com.aven.core.model.User
import javax.inject.Inject

class LoginUseCase @Inject constructor(private val repository: AuthRepository) {
    suspend operator fun invoke(email: String, pass: String): Resource<User> {
        AuthValidator.emailError(email)?.let {
            return Resource.Error(AppError.ValidationError(it))
        }
        AuthValidator.passwordError(pass)?.let {
            return Resource.Error(AppError.ValidationError(it))
        }
        return repository.login(email.trim(), pass)
    }
}
