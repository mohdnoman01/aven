package com.aven.core.network.supabase

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.exceptions.HttpRequestException
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.gotrue.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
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
        val term = query.trim()
        if (term.length < 2) return@dbCall emptyList()
        supabaseClient.postgrest["profiles"]
            .select {
                filter {
                    neq("id", supabaseClient.auth.currentUserOrNull()?.id ?: "")
                    ilike("username", "%$term%")
                }
                order("username", Order.ASCENDING)
                limit(20)
            }
            .decodeList<JsonObject>()
            .map { row ->
                SupabaseProfileRow(
                    id = row.string("id"),
                    username = row.string("username"),
                    bio = row.stringOrNull("bio"),
                    avatarUrl = row.stringOrNull("avatar_url")
                )
            }
    }

    suspend fun searchRooms(query: String): List<SupabaseRoomRow> = dbCall {
        val term = query.trim()
        if (term.length < 2) return@dbCall emptyList()
        supabaseClient.postgrest["rooms"]
            .select {
                filter {
                    eq("is_direct", false)
                    ilike("name", "%$term%")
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
        val term = query.trim()
        if (term.length < 2) return@dbCall emptyList()
        supabaseClient.postgrest["communities"]
            .select {
                filter { ilike("name", "%$term%") }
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

    suspend fun joinCommunity(communityId: String) = dbCall {
        val me = currentUserId()
        supabaseClient.postgrest["community_members"].upsert(
            buildJsonObject {
                put("community_id", communityId)
                put("user_id", me)
                put("role", "member")
            },
            onConflict = "community_id,user_id",
            ignoreDuplicates = true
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

data class SupabaseProfileRow(val id: String, val username: String, val bio: String?, val avatarUrl: String? = null)
data class SupabaseRoomRow(val id: String, val communityId: String, val name: String, val type: String)
data class SupabaseCommunityRow(val id: String, val name: String, val description: String)
