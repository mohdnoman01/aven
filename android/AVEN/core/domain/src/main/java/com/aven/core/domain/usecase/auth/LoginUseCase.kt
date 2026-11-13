package com.aven.core.domain.usecase.auth

import com.aven.core.common.result.Resource
import com.aven.core.domain.repository.AuthRepository
import com.aven.core.model.User
import javax.inject.Inject

class LoginUseCase @Inject constructor(private val repository: AuthRepository) {
    suspend operator fun invoke(email: String, pass: String): Resource<User> {
        return repository.login(email, pass)
    }
}
