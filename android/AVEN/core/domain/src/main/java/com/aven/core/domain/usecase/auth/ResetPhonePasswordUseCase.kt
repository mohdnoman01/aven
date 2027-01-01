package com.aven.core.domain.usecase.auth

import com.aven.core.common.result.AppError
import com.aven.core.common.result.Resource
import com.aven.core.domain.repository.AuthRepository
import com.aven.core.domain.validation.AuthValidator
import javax.inject.Inject

class ResetPhonePasswordUseCase @Inject constructor(private val repository: AuthRepository) {
    suspend operator fun invoke(
        phone: String,
        code: String,
        newPassword: String
    ): Resource<Unit> {
        AuthValidator.phoneError(phone)?.let {
            return Resource.Error(AppError.ValidationError(it))
        }
        AuthValidator.otpError(code)?.let {
            return Resource.Error(AppError.ValidationError(it))
        }
        AuthValidator.passwordError(newPassword)?.let {
            return Resource.Error(AppError.ValidationError(it))
        }
        return repository.resetPhonePassword(
            AuthValidator.normalizePhone(phone)!!,
            code.trim(),
            newPassword
        )
    }
}
