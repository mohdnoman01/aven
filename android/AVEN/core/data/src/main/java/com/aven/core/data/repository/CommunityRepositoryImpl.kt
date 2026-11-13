package com.aven.core.data.repository

import com.aven.core.common.result.Resource
import com.aven.core.domain.repository.CommunityRepository
import com.aven.core.model.Community
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import javax.inject.Inject

class CommunityRepositoryImpl @Inject constructor() : CommunityRepository {
    override fun getCommunities(): Flow<Resource<List<Community>>> {
        val sample = listOf(
            Community("1", "Android Devs", "All about Android development"),
            Community("2", "Design Enthusiasts", "UI/UX showcase and feedback")
        )
        return flowOf(Resource.Success(sample))
    }

    override suspend fun joinCommunity(communityId: String): Resource<Unit> {
        return Resource.Success(Unit)
    }

    override suspend fun leaveCommunity(communityId: String): Resource<Unit> {
        return Resource.Success(Unit)
    }

    override suspend fun createCommunity(community: Community): Resource<Community> {
        return Resource.Success(community)
    }
}
