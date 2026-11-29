package com.aven.core.domain.usecase.auth

import com.aven.core.common.result.AppError
import com.aven.core.common.result.Resource
import com.aven.core.domain.repository.AuthRepository
import com.aven.core.domain.validation.AuthValidator
import com.aven.core.model.User
import javax.inject.Inject

class SignUpUseCase @Inject constructor(private val repository: AuthRepository) {
    suspend operator fun invoke(email: String, pass: String, username: String): Resource<User> {
        val normalizedUsername = username.trim().lowercase()
        AuthValidator.emailError(email)?.let {
            return Resource.Error(AppError.ValidationError(it))
        }
        AuthValidator.passwordError(pass)?.let {
            return Resource.Error(AppError.ValidationError(it))
        }
        AuthValidator.usernameError(normalizedUsername)?.let {
            return Resource.Error(AppError.ValidationError(it))
        }
        return repository.signUp(
            email = email.trim(),
            pass = pass,
            username = normalizedUsername
        )
    }
}
