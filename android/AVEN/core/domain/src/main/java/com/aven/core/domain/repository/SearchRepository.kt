package com.aven.core.domain.repository

import com.aven.core.common.result.Resource
import com.aven.core.model.Community
import com.aven.core.model.Room
import com.aven.core.model.User

data class GlobalSearchResult(
    val users: List<User> = emptyList(),
    val communities: List<Community> = emptyList(),
    val rooms: List<Room> = emptyList()
)

interface SearchRepository {
    suspend fun search(query: String): Resource<GlobalSearchResult>
    suspend fun joinCommunity(communityId: String): Resource<Unit>
}
