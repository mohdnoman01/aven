package com.aven.core.domain.repository

import com.aven.core.common.result.Resource
import com.aven.core.model.PublicProfile
import com.aven.core.model.User

interface ProfileRepository {
    suspend fun getProfile(): Resource<User>
    suspend fun updateUsername(username: String): Resource<Unit>
    suspend fun updateBio(bio: String): Resource<Unit>
    suspend fun updatePrivacy(isPrivate: Boolean): Resource<Unit>
    suspend fun updateShowSeen(showSeen: Boolean): Resource<Unit>
    suspend fun uploadAvatar(bytes: ByteArray): Resource<Unit>
    suspend fun getPublicProfile(userId: String): Resource<PublicProfile?>
}
