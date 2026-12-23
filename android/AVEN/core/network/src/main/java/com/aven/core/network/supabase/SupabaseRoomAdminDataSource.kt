package com.aven.core.network.supabase

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.exceptions.HttpRequestException
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import java.io.IOException
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

data class SupabaseRoomSummary(
    val id: String,
    val name: String,
    val type: String,
    val communityId: String,
    val description: String?,
    val tags: List<String>,
    val rules: String?,
    val callsEnabled: Boolean,
    val memberCount: Int,
    val myRole: String?,
    val joined: Boolean,
    val isDirect: Boolean
)

data class SupabaseRoomMember(
    val userId: String,
    val username: String,
    val displayName: String,
    val avatarUrl: String?,
    val role: String,
    val joinedAt: Long
)

data class SupabaseDiscoverRoom(
    val id: String,
    val name: String,
    val type: String,
    val communityId: String,
    val description: String?,
    val tags: List<String>,
    val memberCount: Int,
    val lastActivityAt: Long?,
    val joined: Boolean
)

class SupabaseRoomAdminDataSource @Inject constructor(
    private val supabaseClient: SupabaseClient
) {
    suspend fun createRoomWithDetails(
        name: String,
        communityId: String,
        roomType: String,
        description: String?,
        tags: List<String>,
        rules: String?
    ): String = dbCall {
        supabaseClient.postgrest.rpc(
            function = "create_room_with_details",
            parameters = buildJsonObject {
                put("p_name", name)
                put("p_community_id", communityId)
                put("p_room_type", roomType)
                if (description.isNullOrBlank()) put("p_description", JsonNull) else put("p_description", description)
                put("p_tags", JsonArray(tags.map(::JsonPrimitive)))
                if (rules.isNullOrBlank()) put("p_rules", JsonNull) else put("p_rules", rules)
            }
        ).decodeAs<String>()
    }

    suspend fun updateRoomSettings(
        roomId: String,
        description: String?,
        tags: List<String>?,
        rules: String?,
        callsEnabled: Boolean?
    ) = dbCall {
        supabaseClient.postgrest.rpc(
            function = "update_room_settings",
            parameters = buildJsonObject {
                put("p_room", roomId)
                if (description == null) put("p_description", JsonNull) else put("p_description", description)
                if (tags == null) put("p_tags", JsonNull) else put("p_tags", JsonArray(tags.map(::JsonPrimitive)))
                if (rules == null) put("p_rules", JsonNull) else put("p_rules", rules)
                if (callsEnabled == null) put("p_calls_enabled", JsonNull) else put("p_calls_enabled", callsEnabled)
            }
        )
        Unit
    }

    suspend fun setMemberRole(roomId: String, userId: String, role: String) = dbCall {
        supabaseClient.postgrest.rpc(
            function = "set_room_member_role",
            parameters = buildJsonObject {
                put("p_room", roomId)
                put("p_user", userId)
                put("p_role", role)
            }
        )
        Unit
    }

    suspend fun removeMember(roomId: String, userId: String) = dbCall {
        supabaseClient.postgrest.rpc(
            function = "remove_room_member",
            parameters = buildJsonObject {
                put("p_room", roomId)
                put("p_user", userId)
            }
        )
        Unit
    }

    suspend fun banMember(roomId: String, userId: String) = dbCall {
        supabaseClient.postgrest.rpc(
            function = "ban_room_member",
            parameters = buildJsonObject {
                put("p_room", roomId)
                put("p_user", userId)
            }
        )
        Unit
    }

    suspend fun deleteMessage(messageId: String) = dbCall {
        supabaseClient.postgrest.rpc(
            function = "delete_room_message",
            parameters = buildJsonObject { put("p_message", messageId) }
        )
        Unit
    }

    suspend fun getRoomSummary(roomId: String): SupabaseRoomSummary? = dbCall {
        val row = supabaseClient.postgrest.rpc(
            function = "get_room_summary",
            parameters = buildJsonObject { put("p_room", roomId) }
        ).decodeList<JsonObject>().firstOrNull() ?: return@dbCall null
        SupabaseRoomSummary(
            id = row.string("id"),
            name = row.string("name"),
            type = row.string("room_type"),
            communityId = row.string("community_id"),
            description = row.stringOrNull("description"),
            tags = row.stringList("tags"),
            rules = row.stringOrNull("rules"),
            callsEnabled = row["calls_enabled"]?.jsonPrimitive?.content?.toBoolean() ?: false,
            memberCount = row["member_count"]?.jsonPrimitive?.content?.toIntOrNull() ?: 0,
            myRole = row.stringOrNull("my_role"),
            joined = row["joined"]?.jsonPrimitive?.content?.toBoolean() ?: false,
            isDirect = row["is_direct_flag"]?.jsonPrimitive?.content?.toBoolean() ?: false
        )
    }

    suspend fun getRoomMembers(roomId: String, beforeMillis: Long?, limit: Int): List<SupabaseRoomMember> = dbCall {
        supabaseClient.postgrest.rpc(
            function = "get_room_members",
            parameters = buildJsonObject {
                put("p_room", roomId)
                put("p_limit", limit)
                if (beforeMillis != null) put("p_before", Instant.ofEpochMilli(beforeMillis).toString()) else put("p_before", JsonNull)
            }
        ).decodeList<JsonObject>().map { row ->
            SupabaseRoomMember(
                userId = row.string("user_id"),
                username = row.string("username"),
                displayName = row.stringOrNull("display_name") ?: row.string("username"),
                avatarUrl = row.stringOrNull("avatar_url"),
                role = row.stringOrNull("role") ?: "MEMBER",
                joinedAt = row.stringOrNull("joined_at")?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrDefault(0L) } ?: 0L
            )
        }
    }

    suspend fun listInterestCatalog(): List<JsonObject> = dbCall {
        supabaseClient.postgrest.rpc(
            function = "list_interest_catalog",
            parameters = buildJsonObject {}
        ).decodeList<JsonObject>()
    }

    suspend fun createRoomV2(
        name: String, communityId: String, description: String?,
        interestIds: List<String>, rules: String?
    ): String = dbCall {
        supabaseClient.postgrest.rpc(
            function = "create_room_with_details_v2",
            parameters = buildJsonObject {
                put("p_name", name)
                put("p_community_id", communityId)
                if (description.isNullOrBlank()) put("p_description", JsonNull) else put("p_description", description)
                put("p_interest_ids", JsonArray(interestIds.map { JsonPrimitive(it) }))
                if (rules.isNullOrBlank()) put("p_rules", JsonNull) else put("p_rules", rules)
                put("p_room_type", "TEXT")
            }
        ).decodeAs<String>()
    }

    suspend fun updateRoomSettingsV2(
        roomId: String, name: String?, description: String?, interestIds: List<String>?
    ) = dbCall {
        supabaseClient.postgrest.rpc(
            function = "update_room_settings_v2",
            parameters = buildJsonObject {
                put("p_room", roomId)
                if (name == null) put("p_name", JsonNull) else put("p_name", name)
                if (description == null) put("p_description", JsonNull) else put("p_description", description)
                if (interestIds == null) put("p_interest_ids", JsonNull)
                else put("p_interest_ids", JsonArray(interestIds.map { JsonPrimitive(it) }))
            }
        )
        Unit
    }

    suspend fun setRoomAvatar(roomId: String, path: String) = dbCall {
        supabaseClient.postgrest.rpc(
            function = "set_room_avatar",
            parameters = buildJsonObject {
                put("p_room", roomId)
                put("p_path", path)
            }
        )
        Unit
    }

    suspend fun getRoomSummaryV2(roomId: String): JsonObject? = dbCall {
        supabaseClient.postgrest.rpc(
            function = "get_room_summary_v2",
            parameters = buildJsonObject { put("p_room", roomId) }
        ).decodeList<JsonObject>().firstOrNull()
    }

    suspend fun discoverRoomsV2(
        tag: String?, interest: String?, query: String?, limit: Int, offset: Int
    ): List<JsonObject> = dbCall {
        supabaseClient.postgrest.rpc(
            function = "discover_rooms_v2",
            parameters = buildJsonObject {
                if (tag.isNullOrBlank()) put("p_tag", JsonNull) else put("p_tag", tag)
                if (interest.isNullOrBlank()) put("p_interest", JsonNull) else put("p_interest", interest)
                if (query.isNullOrBlank()) put("p_query", JsonNull) else put("p_query", query)
                put("p_limit", limit)
                put("p_offset", offset)
            }
        ).decodeList<JsonObject>()
    }

    suspend fun discoverRooms(
        tag: String?,
        interest: String?,
        query: String?,
        limit: Int,
        offset: Int
    ): List<SupabaseDiscoverRoom> = dbCall {
        supabaseClient.postgrest.rpc(
            function = "discover_rooms",
            parameters = buildJsonObject {
                if (tag.isNullOrBlank()) put("p_tag", JsonNull) else put("p_tag", tag)
                if (interest.isNullOrBlank()) put("p_interest", JsonNull) else put("p_interest", interest)
                if (query.isNullOrBlank()) put("p_query", JsonNull) else put("p_query", query)
                put("p_limit", limit)
                put("p_offset", offset)
            }
        ).decodeList<JsonObject>().map { row ->
            SupabaseDiscoverRoom(
                id = row.string("id"),
                name = row.string("name"),
                type = row.string("room_type"),
                communityId = row.string("community_id"),
                description = row.stringOrNull("description"),
                tags = row.stringList("tags"),
                memberCount = row["member_count"]?.jsonPrimitive?.content?.toIntOrNull() ?: 0,
                lastActivityAt = row.stringOrNull("last_activity_at")?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() },
                joined = row["joined"]?.jsonPrimitive?.content?.toBoolean() ?: false
            )
        }
    }

    private fun JsonObject.string(key: String): String =
        this[key]?.jsonPrimitive?.content ?: error("Missing column: $key")

    private fun JsonObject.stringOrNull(key: String): String? =
        this[key]?.takeIf { it !is JsonNull }?.jsonPrimitive?.contentOrNull

    private fun JsonObject.stringList(key: String): List<String> =
        (this[key] as? JsonArray)?.mapNotNull { it.jsonPrimitive.contentOrNull } ?: emptyList()

    private suspend fun <T> dbCall(block: suspend () -> T): T = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: RestException) {
        throw SupabaseAuthException(
            serverMessage = e.error,
            message = e.description ?: e.message ?: "Database request failed",
            cause = e
        )
    } catch (e: HttpRequestException) {
        throw SupabaseNetworkException("Could not reach the server.", e)
    } catch (e: IOException) {
        throw SupabaseNetworkException("Could not reach the server.", e)
    }
}
