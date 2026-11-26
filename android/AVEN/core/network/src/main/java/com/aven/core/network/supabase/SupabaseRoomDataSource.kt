package com.aven.core.network.supabase

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.exceptions.HttpRequestException
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.gotrue.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import java.io.IOException
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

class SupabaseRoomDataSource @Inject constructor(
    private val supabaseClient: SupabaseClient
) {
    suspend fun getRooms(): List<SupabaseRoom> = dbCall {
        supabaseClient.postgrest["rooms"]
            .select { order("name", Order.ASCENDING) }
            .decodeList<JsonObject>()
            .map { row ->
                SupabaseRoom(
                    id = row.string("id"),
                    communityId = row.string("community_id"),
                    name = row.string("name"),
                    type = row.string("room_type")
                )
            }
    }

    suspend fun joinRoom(roomId: String) = dbCall {
        supabaseClient.postgrest["room_members"].upsert(
            buildJsonObject {
                put("room_id", roomId)
                put("user_id", currentUserId())
            },
            onConflict = "room_id,user_id",
            ignoreDuplicates = true
        )
        Unit
    }

    suspend fun getMessages(roomId: String): List<SupabaseMessage> = dbCall {
        supabaseClient.postgrest["messages"]
            .select {
                filter { eq("room_id", roomId) }
                order("created_at", Order.ASCENDING)
            }
            .decodeList<JsonObject>()
            .map(::toSupabaseMessage)
    }

    suspend fun sendMessage(roomId: String, content: String): SupabaseMessage = dbCall {
        val userId = currentUserId()
        val profile = supabaseClient.postgrest["profiles"]
            .select {
                filter { eq("id", userId) }
                limit(1)
            }
            .decodeList<JsonObject>()
            .firstOrNull()

        supabaseClient.postgrest["messages"]
            .insert(
                buildJsonObject {
                    put("room_id", roomId)
                    put("sender_id", userId)
                    put("sender_name", profile?.stringOrNull("username").orEmpty())
                    profile?.stringOrNull("avatar_url")?.let { put("sender_avatar_url", it) }
                    put("body", content)
                }
            ) { select() }
            .decodeSingle<JsonObject>()
            .let(::toSupabaseMessage)
    }

    private suspend fun currentUserId(): String =
        supabaseClient.auth.currentUserOrNull()?.id
            ?: throw SupabaseAuthException(null, "No authenticated user.")

    private fun toSupabaseMessage(row: JsonObject): SupabaseMessage = SupabaseMessage(
        id = row.string("id"),
        roomId = row.string("room_id"),
        senderId = row.string("sender_id"),
        senderName = row.stringOrNull("sender_name").orEmpty(),
        senderAvatarUrl = row.stringOrNull("sender_avatar_url"),
        body = row.string("body"),
        createdAt = Instant.parse(row.string("created_at")).toEpochMilli()
    )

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
