package com.aven.core.domain.usecase.auth

import com.aven.core.common.result.AppError
import com.aven.core.common.result.Resource
import com.aven.core.domain.repository.AuthRepository
import com.aven.core.domain.validation.AuthValidator
import javax.inject.Inject

class ResendPhoneUseCase @Inject constructor(private val repository: AuthRepository) {
    suspend operator fun invoke(phone: String): Resource<Unit> {
        AuthValidator.phoneError(phone)?.let {
            return Resource.Error(AppError.ValidationError(it))
        }
        return repository.resendPhoneOtp(AuthValidator.normalizePhone(phone)!!)
    }
}
