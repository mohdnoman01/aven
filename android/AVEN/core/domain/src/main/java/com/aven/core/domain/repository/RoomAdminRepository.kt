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

interface RoomAdminRepository {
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
