package com.aven.core.data.repository

import com.aven.core.common.result.Resource
import com.aven.core.data.error.toAppError
import com.aven.core.domain.repository.ProfileRepository
import com.aven.core.model.User
import com.aven.core.network.supabase.SupabaseProfileDataSource
import com.aven.core.network.supabase.SupabaseStorageDataSource
import javax.inject.Inject
import kotlinx.coroutines.CancellationException

class ProfileRepositoryImpl @Inject constructor(
    private val dataSource: SupabaseProfileDataSource,
    private val storageDataSource: SupabaseStorageDataSource
) : ProfileRepository {

    override suspend fun getProfile(): Resource<User> = call {
        val profile = dataSource.getCurrentProfile()
        User(
            id = profile.id,
            username = profile.username,
            email = profile.email.orEmpty(),
            bio = profile.bio,
            avatarUrl = profile.avatarUrl,
            isPrivate = profile.isPrivate,
            showSeen = profile.showSeen
        )
    }

    override suspend fun updateUsername(username: String): Resource<Unit> = call {
        dataSource.updateUsername(username)
    }

    override suspend fun updateBio(bio: String): Resource<Unit> = call {
        dataSource.updateBio(bio)
    }

    override suspend fun updatePrivacy(isPrivate: Boolean): Resource<Unit> = call {
        dataSource.updatePrivacy(isPrivate)
    }

    override suspend fun updateShowSeen(showSeen: Boolean): Resource<Unit> = call {
        dataSource.updateShowSeen(showSeen)
    }

    override suspend fun uploadAvatar(bytes: ByteArray): Resource<Unit> = call {
        val url = storageDataSource.uploadAvatar(bytes)
        dataSource.updateAvatarUrl(url)
    }

    override suspend fun getPublicProfile(userId: String): Resource<com.aven.core.model.PublicProfile?> = call {
        dataSource.getPublicProfile(userId)?.let { row ->
            com.aven.core.model.PublicProfile(
                id = row.id,
                username = row.username,
                displayName = row.displayName,
                avatarUrl = row.avatarUrl,
                bio = row.bio,
                interests = row.interests,
                friendshipState = row.friendshipState,
                followState = row.followState,
                mutualFriendsCount = row.mutualFriendsCount,
                mutualFriendsSample = row.mutualFriendsSample,
                isPrivate = row.isPrivate,
                friendshipId = row.friendshipId
            )
        }
    }

    private suspend fun <T> call(block: suspend () -> T): Resource<T> = try {
        Resource.Success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Resource.Error(e.toAppError())
    }
}
