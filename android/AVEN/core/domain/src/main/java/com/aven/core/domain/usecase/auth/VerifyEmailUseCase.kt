package com.aven.core.domain.usecase.auth

import com.aven.core.common.result.AppError
import com.aven.core.common.result.Resource
import com.aven.core.domain.repository.AuthRepository
import com.aven.core.domain.validation.AuthValidator
import com.aven.core.model.User
import javax.inject.Inject

class VerifyEmailUseCase @Inject constructor(private val repository: AuthRepository) {
    suspend operator fun invoke(email: String, code: String): Resource<User> {
        AuthValidator.emailError(email)?.let {
            return Resource.Error(AppError.ValidationError(it))
        }
        AuthValidator.otpError(code)?.let {
            return Resource.Error(AppError.ValidationError(it))
        }
        return repository.verifyEmailOtp(email.trim(), code.trim())
    }
}
