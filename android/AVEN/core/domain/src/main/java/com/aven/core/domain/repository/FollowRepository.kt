package com.aven.core.domain.repository

import com.aven.core.common.result.Resource
import com.aven.core.model.FollowCounts

interface FollowRepository {
    suspend fun isFollowing(targetUserId: String): Resource<Boolean>
    suspend fun getFollowingIds(): Resource<Set<String>>
    suspend fun getCounts(userId: String): Resource<FollowCounts>
    suspend fun follow(targetUserId: String): Resource<Unit>
    suspend fun unfollow(targetUserId: String): Resource<Unit>
    suspend fun getPendingFollowerIds(): Resource<Set<String>>
    suspend fun respondToFollowRequest(followerId: String, accept: Boolean): Resource<Unit>
}
