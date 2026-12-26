package com.aven.core.data.repository

import com.aven.core.common.result.Resource
import com.aven.core.data.error.toAppError
import com.aven.core.domain.repository.CommunityRepository
import com.aven.core.model.Community
import com.aven.core.network.supabase.SupabaseCommunity
import com.aven.core.network.supabase.SupabaseCommunityDataSource
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onStart

class CommunityRepositoryImpl @Inject constructor(
    private val dataSource: SupabaseCommunityDataSource
) : CommunityRepository {

    override fun getCommunities(): Flow<Resource<List<Community>>> = flow<Resource<List<Community>>> {
        emit(Resource.Success(dataSource.getCommunities().map { it.toDomain() }))
    }
        .onStart { emit(Resource.Loading) }
        .catch { throwable ->
            if (throwable is CancellationException) throw throwable
            emit(Resource.Error(throwable.toAppError()))
        }

    override suspend fun joinCommunity(communityId: String): Resource<Unit> = call {
        dataSource.joinCommunity(communityId)
    }

    override suspend fun leaveCommunity(communityId: String): Resource<Unit> = call {
        dataSource.leaveCommunity(communityId)
    }

    override suspend fun createCommunity(community: Community): Resource<Community> = call {
        val slug = dataSource.createCommunity(community.name, community.interests.firstOrNull())
        community.copy(id = slug)
    }

    private fun SupabaseCommunity.toDomain(): Community = Community(
        id = id,
        name = name,
        description = description.orEmpty(),
        isPrivate = visibility == "PRIVATE"
    )

    private suspend fun <T> call(block: suspend () -> T): Resource<T> = try {
        Resource.Success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Resource.Error(e.toAppError())
    }
}
