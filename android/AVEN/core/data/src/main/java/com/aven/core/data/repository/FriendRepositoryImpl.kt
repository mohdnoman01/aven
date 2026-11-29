package com.aven.core.data.repository

import com.aven.core.common.result.Resource
import com.aven.core.data.error.toAppError
import com.aven.core.data.mapper.toDomain
import com.aven.core.domain.repository.FriendRepository
import com.aven.core.model.Friend
import com.aven.core.network.supabase.SupabaseFriendDataSource
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class FriendRepositoryImpl @Inject constructor(
    private val dataSource: SupabaseFriendDataSource
) : FriendRepository {
    override fun getFriends(): Flow<Resource<List<Friend>>> = flow {
        emit(Resource.Loading)
        emit(call { dataSource.getFriends().map { it.toDomain() } })
    }

    override fun getIncomingRequests(): Flow<Resource<List<Friend>>> = flow {
        emit(Resource.Loading)
        emit(call { dataSource.getIncomingRequests().map { it.toDomain() } })
    }

    override fun getOutgoingRequests(): Flow<Resource<List<Friend>>> = flow {
        emit(Resource.Loading)
        emit(call { dataSource.getOutgoingRequests().map { it.toDomain() } })
    }

    override suspend fun searchUsers(query: String): Resource<List<Friend>> = call {
        dataSource.searchUsers(query).map { it.toDomain() }
    }

    override suspend fun sendFriendRequest(friendId: String): Resource<Unit> = call {
        dataSource.sendFriendRequest(friendId)
    }

    override suspend fun acceptFriendRequest(friendshipId: String): Resource<Unit> = call {
        dataSource.acceptFriendRequest(friendshipId)
    }

    override suspend fun declineFriendRequest(friendshipId: String): Resource<Unit> = call {
        dataSource.declineFriendRequest(friendshipId)
    }

    override suspend fun createDirectRoom(friendId: String): Resource<String> = call {
        dataSource.createOrGetDirectRoom(friendId)
    }

    private suspend fun <T> call(block: suspend () -> T): Resource<T> = try {
        Resource.Success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Resource.Error(e.toAppError())
    }
}
