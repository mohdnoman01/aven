package com.aven.core.data.repository

import com.aven.core.common.result.Resource
import com.aven.core.data.error.toAppError
import com.aven.core.domain.repository.GlobalSearchResult
import com.aven.core.domain.repository.SearchRepository
import com.aven.core.model.Community
import com.aven.core.model.Room
import com.aven.core.model.RoomType
import com.aven.core.model.User
import com.aven.core.network.supabase.SupabaseSearchDataSource
import javax.inject.Inject
import kotlinx.coroutines.CancellationException

class SearchRepositoryImpl @Inject constructor(
    private val dataSource: SupabaseSearchDataSource
) : SearchRepository {
    override suspend fun search(query: String): Resource<GlobalSearchResult> = try {
        if (query.trim().length < 2) Resource.Success(GlobalSearchResult()) else {
            val users = dataSource.searchProfiles(query).map { User(id = it.id, username = it.username, email = "", bio = it.bio, avatarUrl = it.avatarUrl) }
            val communities = dataSource.searchCommunities(query).map { Community(id = it.id, name = it.name, description = it.description) }
            val rooms = dataSource.searchRooms(query).map { Room(id = it.id, communityId = it.communityId, name = it.name, type = runCatching { RoomType.valueOf(it.type) }.getOrDefault(RoomType.TEXT)) }
            Resource.Success(GlobalSearchResult(users, communities, rooms))
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Resource.Error(e.toAppError())
    }

    override suspend fun getDiscoverCommunities(limit: Int): Resource<List<Community>> = try {
        Resource.Success(
            dataSource.getDiscoverCommunities(limit)
                .map { Community(id = it.id, name = it.name, description = it.description) }
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Resource.Error(e.toAppError())
    }

    override suspend fun getDiscoverRooms(limit: Int): Resource<List<Room>> = try {
        Resource.Success(
            dataSource.getDiscoverRooms(limit).map {
                Room(
                    id = it.id,
                    communityId = it.communityId,
                    name = it.name,
                    type = runCatching { RoomType.valueOf(it.type) }.getOrDefault(RoomType.TEXT)
                )
            }
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Resource.Error(e.toAppError())
    }

    override suspend fun joinCommunity(communityId: String): Resource<Unit> = try {
        dataSource.joinCommunity(communityId)
        Resource.Success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Resource.Error(e.toAppError())
    }
}
