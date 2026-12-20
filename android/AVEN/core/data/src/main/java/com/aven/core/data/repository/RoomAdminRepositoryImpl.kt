package com.aven.core.data.repository

import com.aven.core.common.result.Resource
import com.aven.core.data.error.toAppError
import com.aven.core.domain.repository.RoomAdminRepository
import com.aven.core.model.DiscoverRoom
import com.aven.core.model.RoomMember
import com.aven.core.model.RoomRole
import com.aven.core.model.RoomSummary
import com.aven.core.model.RoomType
import com.aven.core.network.supabase.SupabaseRoomAdminDataSource
import javax.inject.Inject
import kotlinx.coroutines.CancellationException

class RoomAdminRepositoryImpl @Inject constructor(
    private val dataSource: SupabaseRoomAdminDataSource
) : RoomAdminRepository {

    override suspend fun createRoomWithDetails(
        name: String,
        communityId: String,
        roomType: RoomType,
        description: String?,
        tags: List<String>,
        rules: String?
    ): Resource<String> = call {
        dataSource.createRoomWithDetails(name, communityId, roomType.name, description, tags, rules)
    }

    override suspend fun updateRoomSettings(
        roomId: String,
        description: String?,
        tags: List<String>?,
        rules: String?,
        callsEnabled: Boolean?
    ): Resource<Unit> = call {
        dataSource.updateRoomSettings(roomId, description, tags, rules, callsEnabled)
    }

    override suspend fun setMemberRole(roomId: String, userId: String, role: RoomRole): Resource<Unit> = call {
        dataSource.setMemberRole(roomId, userId, role.name)
    }

    override suspend fun removeMember(roomId: String, userId: String): Resource<Unit> = call {
        dataSource.removeMember(roomId, userId)
    }

    override suspend fun banMember(roomId: String, userId: String): Resource<Unit> = call {
        dataSource.banMember(roomId, userId)
    }

    override suspend fun deleteMessage(messageId: String): Resource<Unit> = call {
        dataSource.deleteMessage(messageId)
    }

    override suspend fun getRoomSummary(roomId: String): Resource<RoomSummary?> = call {
        dataSource.getRoomSummary(roomId)?.let { row ->
            RoomSummary(
                id = row.id,
                name = row.name,
                type = runCatching { RoomType.valueOf(row.type) }.getOrDefault(RoomType.TEXT),
                communityId = row.communityId,
                description = row.description,
                tags = row.tags,
                rules = row.rules,
                callsEnabled = row.callsEnabled,
                memberCount = row.memberCount,
                myRole = row.myRole?.let { runCatching { RoomRole.valueOf(it) }.getOrNull() },
                joined = row.joined,
                isDirect = row.isDirect
            )
        }
    }

    override suspend fun getRoomMembers(roomId: String, before: Long?, limit: Int): Resource<List<RoomMember>> = call {
        dataSource.getRoomMembers(roomId, before, limit).map { row ->
            RoomMember(
                userId = row.userId,
                username = row.username,
                displayName = row.displayName,
                avatarUrl = row.avatarUrl,
                role = runCatching { RoomRole.valueOf(row.role) }.getOrDefault(RoomRole.MEMBER),
                joinedAt = row.joinedAt
            )
        }
    }

    override suspend fun discoverRooms(
        tag: String?,
        interest: String?,
        query: String?,
        limit: Int,
        offset: Int
    ): Resource<List<DiscoverRoom>> = call {
        dataSource.discoverRooms(tag, interest, query, limit, offset).map { row ->
            DiscoverRoom(
                id = row.id,
                name = row.name,
                type = runCatching { RoomType.valueOf(row.type) }.getOrDefault(RoomType.TEXT),
                communityId = row.communityId,
                description = row.description,
                tags = row.tags,
                memberCount = row.memberCount,
                lastActivityAt = row.lastActivityAt,
                joined = row.joined
            )
        }
    }

    private suspend fun <T> call(block: suspend () -> T): Resource<T> = try {
        Resource.Success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Resource.Error(e.toAppError())
    }
}
