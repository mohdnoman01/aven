package com.aven.core.domain.usecase.auth

import com.aven.core.common.result.AppError
import com.aven.core.common.result.Resource
import com.aven.core.domain.repository.AuthRepository
import com.aven.core.domain.validation.AuthValidator
import javax.inject.Inject

class RequestPhonePasswordResetUseCase @Inject constructor(
    private val repository: AuthRepository
) {
    suspend operator fun invoke(phone: String): Resource<Unit> {
        AuthValidator.phoneError(phone)?.let {
            return Resource.Error(AppError.ValidationError(it))
        }
        return repository.requestPhonePasswordReset(AuthValidator.normalizePhone(phone)!!)
    }
}
