package com.aven.core.domain.usecase.community

import com.aven.core.common.result.Resource
import com.aven.core.domain.repository.CommunityRepository
import com.aven.core.model.Community
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class GetCommunitiesUseCase @Inject constructor(private val repository: CommunityRepository) {
    operator fun invoke(): Flow<Resource<List<Community>>> {
        return repository.getCommunities()
    }
}
