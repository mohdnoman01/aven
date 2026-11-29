package com.aven.core.domain.repository

import com.aven.core.common.result.Resource
import com.aven.core.model.Friend
import kotlinx.coroutines.flow.Flow

interface FriendRepository {
    fun getFriends(): Flow<Resource<List<Friend>>>
    fun getIncomingRequests(): Flow<Resource<List<Friend>>>
    fun getOutgoingRequests(): Flow<Resource<List<Friend>>>
    suspend fun searchUsers(query: String): Resource<List<Friend>>
    suspend fun sendFriendRequest(friendId: String): Resource<Unit>
    suspend fun acceptFriendRequest(friendshipId: String): Resource<Unit>
    suspend fun declineFriendRequest(friendshipId: String): Resource<Unit>
    suspend fun createDirectRoom(friendId: String): Resource<String>
}
