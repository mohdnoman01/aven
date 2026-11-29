package com.aven.core.domain.repository

import com.aven.core.common.result.Resource
import com.aven.core.model.UserProfile
import kotlinx.coroutines.flow.Flow

interface UserRepository {
    fun getUserProfile(userId: String): Flow<Resource<UserProfile>>
    suspend fun updateProfile(profile: UserProfile): Resource<Unit>
}
