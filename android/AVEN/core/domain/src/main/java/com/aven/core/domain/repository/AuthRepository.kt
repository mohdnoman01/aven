package com.aven.core.domain.repository

import com.aven.core.common.result.Resource
import com.aven.core.model.User
import kotlinx.coroutines.flow.Flow

interface AuthRepository {
    suspend fun login(email: String, pass: String): Resource<User>
    suspend fun signUp(email: String, pass: String, username: String): Resource<User>
    suspend fun logout(): Resource<Unit>
    fun getCurrentUser(): Flow<User?>
}
