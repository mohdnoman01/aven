package com.aven.core.data.repository

import com.aven.core.common.result.Resource
import com.aven.core.domain.repository.AuthRepository
import com.aven.core.model.User
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import javax.inject.Inject

class AuthRepositoryImpl @Inject constructor() : AuthRepository {
    override suspend fun login(email: String, pass: String): Resource<User> {
        return Resource.Success(User(id = "1", username = "demo", email = email))
    }

    override suspend fun signUp(email: String, pass: String, username: String): Resource<User> {
        return Resource.Success(User(id = "1", username = username, email = email))
    }

    override suspend fun logout(): Resource<Unit> {
        return Resource.Success(Unit)
    }

    override fun getCurrentUser(): Flow<User?> {
        return flowOf(User(id = "1", username = "demo", email = "demo@aven.com"))
    }
}
