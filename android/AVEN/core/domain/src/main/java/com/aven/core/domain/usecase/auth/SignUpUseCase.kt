package com.aven.core.domain.usecase.auth

import com.aven.core.common.result.Resource
import com.aven.core.domain.repository.AuthRepository
import com.aven.core.model.User
import javax.inject.Inject

class SignUpUseCase @Inject constructor(private val repository: AuthRepository) {
    suspend operator fun invoke(email: String, pass: String, username: String): Resource<User> {
        return repository.signUp(email, pass, username)
    }
}
