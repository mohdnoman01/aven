package com.aven.core.domain.repository

import com.aven.core.common.result.Resource
import com.aven.core.model.DiscoverRoom
import com.aven.core.model.RoomMember
import com.aven.core.model.RoomRole
import com.aven.core.model.RoomSummary
import com.aven.core.model.RoomType

data class DiscoverRoomsParams(
    val tag: String? = null,
    val interest: String? = null,
    val query: String? = null,
    val limit: Int = 20,
    val offset: Int = 0
)

typealias DiscoverRoomItem = com.aven.core.model.DiscoverRoom

data class InterestCatalogEntry(
    val categoryId: String,
    val categoryLabel: String,
    val categorySort: Int,
    val interestId: String,
    val interestLabel: String
)

data class RoomSummaryV2(
    val id: String,
    val name: String,
    val type: com.aven.core.model.RoomType = com.aven.core.model.RoomType.TEXT,
    val communityId: String,
    val avatarPath: String? = null,
    val description: String? = null,
    val tags: List<String> = emptyList(),
    val interests: List<String> = emptyList(),
    val rules: String? = null,
    val callsEnabled: Boolean = false,
    val memberCount: Int = 0,
    val myRole: com.aven.core.model.RoomRole? = null,
    val joined: Boolean = false,
    val isDirect: Boolean = false,
    val owner: RoomPerson? = null,
    val admins: List<RoomPerson> = emptyList()
)

data class RoomPerson(
    val userId: String,
    val username: String,
    val displayName: String,
    val avatarUrl: String? = null
)

data class DiscoverRoomV2(
    val id: String,
    val name: String,
    val type: com.aven.core.model.RoomType = com.aven.core.model.RoomType.TEXT,
    val communityId: String,
    val avatarPath: String? = null,
    val description: String? = null,
    val interests: List<String> = emptyList(),
    val memberCount: Int = 0,
    val lastActivityAt: Long? = null,
    val joined: Boolean = false
)

interface RoomAdminRepository {
    suspend fun listInterestCatalog(): Resource<List<InterestCatalogEntry>>
    suspend fun createRoomV2(
        name: String, communityId: String, description: String?,
        interestIds: List<String>, rules: String?
    ): Resource<String>
    suspend fun updateRoomSettingsV2(
        roomId: String, name: String?, description: String?, interestIds: List<String>?
    ): Resource<Unit>
    suspend fun setRoomAvatar(roomId: String, path: String): Resource<Unit>
    suspend fun getRoomSummaryV2(roomId: String): Resource<RoomSummaryV2?>
    suspend fun discoverRoomsV2(
        tag: String?, interest: String?, query: String?, limit: Int, offset: Int
    ): Resource<List<DiscoverRoomV2>>
    suspend fun createRoomWithDetails(
        name: String,
        communityId: String,
        roomType: RoomType = RoomType.TEXT,
        description: String? = null,
        tags: List<String> = emptyList(),
        rules: String? = null
    ): Resource<String>

    suspend fun updateRoomSettings(
        roomId: String,
        description: String? = null,
        tags: List<String>? = null,
        rules: String? = null,
        callsEnabled: Boolean? = null
    ): Resource<Unit>

    suspend fun setMemberRole(roomId: String, userId: String, role: RoomRole): Resource<Unit>
    suspend fun removeMember(roomId: String, userId: String): Resource<Unit>
    suspend fun banMember(roomId: String, userId: String): Resource<Unit>
    suspend fun deleteMessage(messageId: String): Resource<Unit>
    suspend fun getRoomSummary(roomId: String): Resource<RoomSummary?>
    suspend fun getRoomMembers(roomId: String, before: Long? = null, limit: Int = 50): Resource<List<RoomMember>>
    suspend fun discoverRooms(
        tag: String? = null,
        interest: String? = null,
        query: String? = null,
        limit: Int = 20,
        offset: Int = 0
    ): Resource<List<DiscoverRoom>>
}
