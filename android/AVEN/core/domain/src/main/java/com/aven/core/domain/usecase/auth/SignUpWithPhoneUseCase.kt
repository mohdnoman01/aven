package com.aven.core.domain.usecase.auth

import com.aven.core.common.result.AppError
import com.aven.core.common.result.Resource
import com.aven.core.domain.repository.AuthRepository
import com.aven.core.domain.validation.AuthValidator
import javax.inject.Inject

class SignUpWithPhoneUseCase @Inject constructor(private val repository: AuthRepository) {
    suspend operator fun invoke(phone: String, pass: String, username: String): Resource<Unit> {
        val normalizedUsername = username.trim().lowercase()
        AuthValidator.phoneError(phone)?.let {
            return Resource.Error(AppError.ValidationError(it))
        }
        AuthValidator.passwordError(pass)?.let {
            return Resource.Error(AppError.ValidationError(it))
        }
        AuthValidator.usernameError(normalizedUsername)?.let {
            return Resource.Error(AppError.ValidationError(it))
        }
        return repository.signUpWithPhone(
            phone = AuthValidator.normalizePhone(phone)!!,
            pass = pass,
            username = normalizedUsername
        )
    }
}
