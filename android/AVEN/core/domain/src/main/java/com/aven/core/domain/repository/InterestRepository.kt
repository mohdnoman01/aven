package com.aven.core.domain.repository

import com.aven.core.common.result.Resource
import com.aven.core.model.Interest
import kotlinx.coroutines.flow.Flow

interface InterestRepository {
    fun getAllInterests(): Flow<Resource<List<Interest>>>
    suspend fun saveUserInterests(interestIds: List<String>): Resource<Unit>
}
