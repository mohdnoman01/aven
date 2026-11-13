package com.aven.core.data.repository

import com.aven.core.common.result.Resource
import com.aven.core.domain.repository.UserRepository
import com.aven.core.model.User
import com.aven.core.model.UserProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import javax.inject.Inject

class UserRepositoryImpl @Inject constructor() : UserRepository {
    override fun getUserProfile(userId: String): Flow<Resource<UserProfile>> {
        val user = User(id = userId, username = "DemoUser", email = "demo@aven.com")
        return flowOf(Resource.Success(UserProfile(user = user, bio = "AVEN Enthusiast")))
    }

    override suspend fun updateProfile(profile: UserProfile): Resource<Unit> {
        return Resource.Success(Unit)
    }
}
