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
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

class SupabaseSearchDataSource @Inject constructor(
    private val supabaseClient: SupabaseClient
) {
    suspend fun searchProfiles(query: String): List<SupabaseProfileRow> = dbCall {
        val term = query.trim().take(50)
        if (term.length < 2) return@dbCall emptyList()
        // Server-side prefix search: excludes self and blocked pairs.
        supabaseClient.postgrest.rpc(
            function = "search_profiles",
            parameters = buildJsonObject {
                put("p_query", term)
                put("p_limit", 20)
            }
        ).decodeList<JsonObject>()
            .map { row ->
                SupabaseProfileRow(
                    id = row.string("id"),
                    username = row.string("username"),
                    displayName = row.stringOrNull("display_name"),
                    avatarUrl = row.stringOrNull("avatar_url"),
                    friendshipState = row.stringOrNull("friendship_state")
                )
            }
    }

    suspend fun searchRooms(query: String): List<SupabaseRoomRow> = dbCall {
        val term = query.trim().take(50)
        if (term.length < 2) return@dbCall emptyList()
        supabaseClient.postgrest["rooms"]
            .select {
                filter {
                    eq("is_direct", false)
                    ilike("name", "%${escapeLikePattern(term)}%")
                }
                order("name", Order.ASCENDING)
                limit(20)
            }
            .decodeList<JsonObject>()
            .map { row ->
                SupabaseRoomRow(
                    id = row.string("id"),
                    communityId = row.string("community_id"),
                    name = row.string("name"),
                    type = row.string("room_type")
                )
            }
    }

    suspend fun searchCommunities(query: String): List<SupabaseCommunityRow> = dbCall {
        val term = query.trim().take(50)
        if (term.length < 2) return@dbCall emptyList()
        supabaseClient.postgrest["communities"]
            .select {
                filter { ilike("name", "%${escapeLikePattern(term)}%") }
                order("name", Order.ASCENDING)
                limit(20)
            }
            .decodeList<JsonObject>()
            .map { row ->
                SupabaseCommunityRow(
                    id = row.string("id"),
                    name = row.string("name"),
                    description = row.stringOrNull("description").orEmpty()
                )
            }
    }

    suspend fun getDiscoverCommunities(limit: Int): List<SupabaseCommunityRow> = dbCall {
        supabaseClient.postgrest["communities"]
            .select {
                order("name", Order.ASCENDING)
                limit(limit.coerceIn(1, 20).toLong())
            }
            .decodeList<JsonObject>()
            .map { row ->
                SupabaseCommunityRow(
                    id = row.string("id"),
                    name = row.string("name"),
                    description = row.stringOrNull("description").orEmpty()
                )
            }
    }

    suspend fun getDiscoverRooms(limit: Int): List<SupabaseRoomRow> = dbCall {
        supabaseClient.postgrest["rooms"]
            .select {
                filter { eq("is_direct", false) }
                order("name", Order.ASCENDING)
                limit(limit.coerceIn(1, 20).toLong())
            }
            .decodeList<JsonObject>()
            .map { row ->
                SupabaseRoomRow(
                    id = row.string("id"),
                    communityId = row.string("community_id"),
                    name = row.string("name"),
                    type = row.string("room_type")
                )
            }
    }

    suspend fun joinCommunity(communityId: String) = dbCall {
        supabaseClient.postgrest.rpc(
            function = "join_community",
            parameters = buildJsonObject { put("p_community_id", communityId) }
        )
        Unit
    }

    private suspend fun currentUserId(): String =
        supabaseClient.auth.currentUserOrNull()?.id ?: throw SupabaseAuthException(null, "No authenticated user.")

    private fun JsonObject.string(key: String): String = this[key]?.jsonPrimitive?.content ?: error("Missing column: $key")
    private fun JsonObject.stringOrNull(key: String): String? = this[key]?.takeIf { it !is JsonNull }?.jsonPrimitive?.contentOrNull

    private suspend fun <T> dbCall(block: suspend () -> T): T = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: RestException) {
        throw SupabaseAuthException(serverMessage = e.error, message = e.description ?: e.message ?: "Database request failed", cause = e)
    } catch (e: HttpRequestException) {
        throw SupabaseNetworkException("Could not reach the server.", e)
    } catch (e: IOException) {
        throw SupabaseNetworkException("Could not reach the server.", e)
    }
}

data class SupabaseProfileRow(
    val id: String,
    val username: String,
    val displayName: String? = null,
    val bio: String? = null,
    val avatarUrl: String? = null,
    val friendshipState: String? = null
)

// Escape LIKE wildcards so user input matches literally (backslash is the
// default LIKE escape character in Postgres/PostgREST).
internal fun escapeLikePattern(term: String): String = term
    .replace("\\", "\\\\")
    .replace("%", "\\%")
    .replace("_", "\\_")
data class SupabaseRoomRow(val id: String, val communityId: String, val name: String, val type: String)
data class SupabaseCommunityRow(val id: String, val name: String, val description: String)
