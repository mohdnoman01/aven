package com.aven.core.network.supabase

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.exceptions.HttpRequestException
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.gotrue.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.postgrest.query.filter.FilterOperator
import io.github.jan.supabase.postgrest.rpc
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.postgresChangeFlow
import java.io.IOException
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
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

    suspend fun getJoinedRooms(): List<SupabaseRoom> = dbCall {
        val joinedIds = supabaseClient.postgrest["room_members"]
            .select { filter { eq("user_id", currentUserId()) } }
            .decodeList<JsonObject>()
            .map { it.string("room_id") }
            .toSet()
        getRooms().filter { it.id in joinedIds }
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

    suspend fun createRoom(name: String, communityId: String): String = dbCall {
        supabaseClient.postgrest.rpc(
            "create_room",
            buildJsonObject {
                put("p_name", name)
                put("p_community_id", communityId)
                put("p_room_type", "TEXT")
            }
        ).decodeAs<String>()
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

    fun observeMessages(roomId: String): Flow<List<SupabaseMessage>> = callbackFlow {
        val channel = supabaseClient.channel("room-messages-$roomId")
        val changes = channel.postgresChangeFlow<PostgresAction.Insert>(schema = "public") {
            table = "messages"
            filter("room_id", FilterOperator.EQ, roomId)
        }
        var messages = emptyList<SupabaseMessage>()
        var collector: Job? = null
        fun publish(incoming: List<SupabaseMessage>) {
            messages = mergeMessages(messages, incoming)
            trySend(messages)
        }
        try {
            collector = changes
                .map { toSupabaseMessage(it.record) }
                .onEach { publish(listOf(it)) }
                .launchIn(this)
            channel.subscribe()
            publish(getMessages(roomId))
            awaitClose { collector.cancel() }
        } finally {
            collector?.cancel()
            channel.unsubscribe()
        }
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

internal fun mergeMessages(
    current: List<SupabaseMessage>,
    incoming: List<SupabaseMessage>
): List<SupabaseMessage> = (current + incoming)
    .distinctBy { it.id }
    .sortedBy { it.createdAt }
