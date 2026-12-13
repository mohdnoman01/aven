package com.aven.core.data.repository

import com.aven.core.common.result.Resource
import com.aven.core.data.error.toAppError
import com.aven.core.domain.repository.FollowRepository
import com.aven.core.model.FollowCounts
import com.aven.core.network.supabase.SupabaseFollowDataSource
import javax.inject.Inject
import kotlinx.coroutines.CancellationException

class FollowRepositoryImpl @Inject constructor(
    private val dataSource: SupabaseFollowDataSource
) : FollowRepository {
    override suspend fun isFollowing(targetUserId: String): Resource<Boolean> = call {
        dataSource.isFollowing(targetUserId)
    }

    override suspend fun getFollowingIds(): Resource<Set<String>> = call { dataSource.getFollowingIds() }

    override suspend fun getCounts(userId: String): Resource<FollowCounts> = call {
        dataSource.getCounts(userId).let { FollowCounts(followers = it.followers, following = it.following) }
    }

    override suspend fun follow(targetUserId: String): Resource<Unit> = call { dataSource.follow(targetUserId) }

    override suspend fun unfollow(targetUserId: String): Resource<Unit> = call { dataSource.unfollow(targetUserId) }

    override suspend fun getPendingFollowerIds(): Resource<Set<String>> = call { dataSource.getPendingFollowerIds() }

    override suspend fun respondToFollowRequest(followerId: String, accept: Boolean): Resource<Unit> = call {
        dataSource.respondToFollowRequest(followerId, accept)
    }

    private suspend fun <T> call(block: suspend () -> T): Resource<T> = try {
        Resource.Success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Resource.Error(e.toAppError())
    }
}
