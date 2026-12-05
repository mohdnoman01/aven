package com.aven.core.data.repository

import com.aven.core.common.result.Resource
import com.aven.core.data.error.toAppError
import com.aven.core.data.mapper.toDomain
import com.aven.core.domain.repository.InterestRepository
import com.aven.core.model.Interest
import com.aven.core.network.supabase.SupabaseInterestDataSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import javax.inject.Inject

class InterestRepositoryImpl @Inject constructor(
    private val dataSource: SupabaseInterestDataSource
) : InterestRepository {
    override fun getAllInterests(): Flow<Resource<List<Interest>>> = flow {
        emit(Resource.Loading)
        emit(call { dataSource.getInterests().map { it.toDomain() } })
    }

    override fun getMyInterestIds(): Flow<Resource<List<String>>> = flow {
        emit(Resource.Loading)
        emit(call { dataSource.getMyInterestIds() })
    }

    override suspend fun saveUserInterests(interestIds: List<String>): Resource<Unit> = call {
        dataSource.setMyInterests(interestIds)
    }

    private suspend fun <T> call(block: suspend () -> T): Resource<T> = try {
        Resource.Success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Resource.Error(e.toAppError())
    }
}
