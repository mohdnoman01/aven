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

    override suspend fun listInterestCatalog(): Resource<List<com.aven.core.domain.repository.InterestCatalogEntry>> = call {
        dataSource.listInterestCatalog().map { row ->
            fun str(key: String): String =
                row[key]?.let { (it as? kotlinx.serialization.json.JsonPrimitive)?.content } ?: ""
            com.aven.core.domain.repository.InterestCatalogEntry(
                categoryId = str("category_id"),
                categoryLabel = str("category_label"),
                categorySort = str("category_sort").toIntOrNull() ?: 0,
                interestId = str("interest_id"),
                interestLabel = str("interest_label")
            )
        }
    }

    override suspend fun createRoomV2(
        name: String, communityId: String, description: String?,
        interestIds: List<String>, rules: String?
    ): Resource<String> = call {
        dataSource.createRoomV2(name, communityId, description, interestIds, rules)
    }

    override suspend fun updateRoomSettingsV2(
        roomId: String, name: String?, description: String?, interestIds: List<String>?
    ): Resource<Unit> = call {
        dataSource.updateRoomSettingsV2(roomId, name, description, interestIds)
    }

    override suspend fun setRoomAvatar(roomId: String, path: String): Resource<Unit> = call {
        dataSource.setRoomAvatar(roomId, path)
    }

    override suspend fun getRoomSummaryV2(roomId: String): Resource<com.aven.core.domain.repository.RoomSummaryV2?> = call {
        dataSource.getRoomSummaryV2(roomId)?.let { row ->
            fun str(key: String): String =
                row[key]?.let { (it as? kotlinx.serialization.json.JsonPrimitive)?.content } ?: ""
            fun strList(key: String): List<String> =
                (row[key] as? kotlinx.serialization.json.JsonArray)
                    ?.mapNotNull { (it as? kotlinx.serialization.json.JsonPrimitive)?.content } ?: emptyList()
            val ownerId = str("owner_id").takeIf { it.isNotBlank() }
            com.aven.core.domain.repository.RoomSummaryV2(
                id = str("id"),
                name = str("name"),
                type = runCatching { com.aven.core.model.RoomType.valueOf(str("room_type")) }
                    .getOrDefault(com.aven.core.model.RoomType.TEXT),
                communityId = str("community_id"),
                avatarPath = str("avatar_path").takeIf { it.isNotBlank() },
                description = str("description").takeIf { it.isNotBlank() },
                tags = strList("tags"),
                interests = strList("interests"),
                rules = str("rules").takeIf { it.isNotBlank() },
                callsEnabled = str("calls_enabled").toBoolean(),
                memberCount = str("member_count").toIntOrNull() ?: 0,
                myRole = str("my_role").takeIf { it.isNotBlank() }
                    ?.let { runCatching { com.aven.core.model.RoomRole.valueOf(it) }.getOrNull() },
                joined = str("joined").toBoolean(),
                isDirect = str("is_direct_flag").toBoolean(),
                owner = ownerId?.let {
                    com.aven.core.domain.repository.RoomPerson(
                        userId = it,
                        username = str("owner_username"),
                        displayName = str("owner_display_name"),
                        avatarUrl = str("owner_avatar_url").takeIf { a -> a.isNotBlank() }
                    )
                },
                admins = ((row["admins"] as? kotlinx.serialization.json.JsonArray) ?: emptyList()).mapNotNull { el ->
                    val obj = el as? kotlinx.serialization.json.JsonObject ?: return@mapNotNull null
                    fun oStr(key: String): String =
                        obj[key]?.let { (it as? kotlinx.serialization.json.JsonPrimitive)?.content } ?: ""
                    com.aven.core.domain.repository.RoomPerson(
                        userId = oStr("user_id"),
                        username = oStr("username"),
                        displayName = oStr("display_name"),
                        avatarUrl = oStr("avatar_url").takeIf { it.isNotBlank() }
                    )
                }
            )
        }
    }

    override suspend fun discoverRoomsV2(
        tag: String?, interest: String?, query: String?, limit: Int, offset: Int
    ): Resource<List<com.aven.core.domain.repository.DiscoverRoomV2>> = call {
        dataSource.discoverRoomsV2(tag, interest, query, limit, offset).map { row ->
            fun str(key: String): String =
                row[key]?.let { (it as? kotlinx.serialization.json.JsonPrimitive)?.content } ?: ""
            fun strList(key: String): List<String> =
                (row[key] as? kotlinx.serialization.json.JsonArray)
                    ?.mapNotNull { (it as? kotlinx.serialization.json.JsonPrimitive)?.content } ?: emptyList()
            com.aven.core.domain.repository.DiscoverRoomV2(
                id = str("id"),
                name = str("name"),
                type = runCatching { com.aven.core.model.RoomType.valueOf(str("room_type")) }
                    .getOrDefault(com.aven.core.model.RoomType.TEXT),
                communityId = str("community_id"),
                avatarPath = str("avatar_path").takeIf { it.isNotBlank() },
                description = str("description").takeIf { it.isNotBlank() },
                interests = strList("interests"),
                memberCount = str("member_count").toIntOrNull() ?: 0,
                lastActivityAt = str("last_activity_at").takeIf { it.isNotBlank() }
                    ?.let { runCatching { java.time.Instant.parse(it).toEpochMilli() }.getOrNull() },
                joined = str("joined").toBoolean()
            )
        }
    }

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
