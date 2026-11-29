package com.aven.core.domain.usecase.community

import com.aven.core.common.result.Resource
import com.aven.core.domain.repository.CommunityRepository
import javax.inject.Inject

class LeaveCommunityUseCase @Inject constructor(private val repository: CommunityRepository) {
    suspend operator fun invoke(communityId: String): Resource<Unit> {
        return repository.leaveCommunity(communityId)
    }
}
