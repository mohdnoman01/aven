package com.aven.core.network.supabase

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.exceptions.HttpRequestException
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.gotrue.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.postgrest.rpc
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

data class SupabaseFriend(
    val id: String,
    val username: String,
    val bio: String?,
    val avatarUrl: String? = null,
    val friendshipId: String? = null,
    val status: String? = null,
    val incoming: Boolean = false
)

class SupabaseFriendDataSource @Inject constructor(
    private val supabaseClient: SupabaseClient
) {
    suspend fun searchUsers(query: String): List<SupabaseFriend> = dbCall {
        val term = query.trim().take(50)
        if (term.length < 2) return@dbCall emptyList()
        supabaseClient.postgrest["profiles"]
            .select {
                filter {
                    neq("id", currentUserId())
                    ilike("username", "%${escapeLikePattern(term)}%")
                }
                order("username", Order.ASCENDING)
                limit(10)
            }
            .decodeList<JsonObject>()
            .map(::toSearchFriend)
    }

    suspend fun getFriends(): List<SupabaseFriend> = dbCall {
        val me = currentUserId()
        val rows = friendshipRows("ACCEPTED")
        val profiles = profilesFor(rows.map { otherId(it, me) }.toSet())
        rows.map { toFriend(it, profiles, me) }
    }

    suspend fun getIncomingRequests(): List<SupabaseFriend> = dbCall {
        val me = currentUserId()
        val rows = friendshipRows("PENDING", "friend_id", me)
        val profiles = profilesFor(rows.map { it.string("user_id") }.toSet())
        rows.map { toFriend(it, profiles, me) }
    }

    suspend fun getOutgoingRequests(): List<SupabaseFriend> = dbCall {
        val me = currentUserId()
        val rows = friendshipRows("PENDING", "user_id", me)
        val profiles = profilesFor(rows.map { it.string("friend_id") }.toSet())
        rows.map { toFriend(it, profiles, me) }
    }

    suspend fun sendFriendRequest(friendId: String) = dbCall {
        supabaseClient.postgrest["friendships"].insert(
            buildJsonObject {
                put("user_id", currentUserId())
                put("friend_id", friendId)
                put("status", "PENDING")
            }
        )
        Unit
    }

    suspend fun acceptFriendRequest(friendshipId: String) = dbCall {
        supabaseClient.postgrest["friendships"].update(
            buildJsonObject { put("status", "ACCEPTED") }
        ) {
            filter {
                eq("id", friendshipId)
                eq("friend_id", currentUserId())
            }
        }
        Unit
    }

    suspend fun declineFriendRequest(friendshipId: String) = dbCall {
        supabaseClient.postgrest["friendships"].delete {
            filter { eq("id", friendshipId) }
        }
        Unit
    }

    suspend fun createOrGetDirectRoom(friendId: String): String = dbCall {
        supabaseClient.postgrest.rpc(
            function = "create_or_get_direct_room",
            parameters = buildJsonObject { put("other_user", friendId) }
        ).decodeAs<String>()
    }

    private suspend fun friendshipRows(
        status: String,
        directionColumn: String? = null,
        directionValue: String? = null
    ): List<JsonObject> = supabaseClient.postgrest["friendships"]
        .select {
            filter {
                eq("status", status)
                if (directionColumn != null && directionValue != null) {
                    eq(directionColumn, directionValue)
                }
            }
            order("created_at", Order.DESCENDING)
            limit(if (status == "ACCEPTED") 500 else 200)
        }
        .decodeList<JsonObject>()

    private suspend fun profilesFor(ids: Set<String>): Map<String, JsonObject> {
        if (ids.isEmpty()) return emptyMap()
        return supabaseClient.postgrest["profiles"]
            .select { filter { isIn("id", ids.toList()) } }
            .decodeList<JsonObject>()
            .associateBy { it.string("id") }
    }

    private fun toSearchFriend(row: JsonObject): SupabaseFriend = SupabaseFriend(
        id = row.string("id"),
        username = row.string("username"),
        bio = row.stringOrNull("bio"),
        avatarUrl = row.stringOrNull("avatar_url")
    )

    private fun toFriend(
        row: JsonObject,
        profiles: Map<String, JsonObject>,
        me: String
    ): SupabaseFriend {
        val otherId = otherId(row, me)
        val profile = profiles[otherId]
        return SupabaseFriend(
            id = otherId,
            username = profile?.stringOrNull("username") ?: "unknown",
            bio = profile?.stringOrNull("bio"),
            avatarUrl = profile?.stringOrNull("avatar_url"),
            friendshipId = row.string("id"),
            status = row.string("status"),
            incoming = row.string("friend_id") == me
        )
    }

    private fun otherId(row: JsonObject, me: String): String =
        if (row.string("user_id") == me) row.string("friend_id") else row.string("user_id")

    private suspend fun currentUserId(): String =
        supabaseClient.auth.currentUserOrNull()?.id
            ?: throw SupabaseAuthException(null, "No authenticated user.")

    private fun JsonObject.string(key: String): String =
        this[key]?.jsonPrimitive?.content ?: error("Missing column: $key")

    private fun JsonObject.stringOrNull(key: String): String? =
        this[key]?.takeIf { it !is JsonNull }?.jsonPrimitive?.content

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
