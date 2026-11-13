package com.aven.core.domain.repository

import com.aven.core.common.result.Resource
import com.aven.core.model.Community
import kotlinx.coroutines.flow.Flow

interface CommunityRepository {
    fun getCommunities(): Flow<Resource<List<Community>>>
    suspend fun joinCommunity(communityId: String): Resource<Unit>
    suspend fun leaveCommunity(communityId: String): Resource<Unit>
    suspend fun createCommunity(community: Community): Resource<Community>
}
