package com.aven.core.data.repository

import com.aven.core.common.result.Resource
import com.aven.core.domain.repository.InterestRepository
import com.aven.core.model.Interest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import javax.inject.Inject

class InterestRepositoryImpl @Inject constructor() : InterestRepository {
    override fun getAllInterests(): Flow<Resource<List<Interest>>> {
        val list = listOf(
            Interest("1", "Android", "Tech"),
            Interest("2", "AI & ML", "Tech"),
            Interest("3", "Music", "Art")
        )
        return flowOf(Resource.Success(list))
    }

    override suspend fun saveUserInterests(interestIds: List<String>): Resource<Unit> {
        return Resource.Success(Unit)
    }
}
