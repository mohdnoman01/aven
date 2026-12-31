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
import io.github.jan.supabase.realtime.RealtimeChannel
import io.github.jan.supabase.realtime.broadcast
import io.github.jan.supabase.realtime.broadcastFlow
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
import kotlinx.serialization.json.contentOrNull

class SupabaseRoomDataSource @Inject constructor(
    private val supabaseClient: SupabaseClient
) {
    suspend fun getRooms(): List<SupabaseRoom> = dbCall {
        retryTransientReads {
        supabaseClient.postgrest["rooms"]
            .select {
                order("name", Order.ASCENDING)
                limit(500)
            }
            .decodeList<JsonObject>()
            .map { row ->
                SupabaseRoom(
                    id = row.string("id"),
                    communityId = row.string("community_id"),
                    name = row.string("name"),
                    type = row.string("room_type"),
                    isDirect = row.booleanOrFalse("is_direct"),
                    dmKey = row.stringOrNull("dm_key")
                )
            }
        }
    }

    suspend fun getJoinedRooms(): List<SupabaseRoom> = dbCall {
        val me = currentUserId()
        val joinedIds = supabaseClient.postgrest["room_members"]
            .select {
                filter { eq("user_id", me) }
                limit(500)
            }
            .decodeList<JsonObject>()
            .map { it.string("room_id") }
            .toSet()
        // Fetch only joined rooms (was: full catalog then filter client-side).
        val baseRooms = if (joinedIds.isEmpty()) emptyList() else supabaseClient.postgrest["rooms"]
            .select {
                filter { isIn("id", joinedIds.toList()) }
                order("name", Order.ASCENDING)
            }
            .decodeList<JsonObject>()
            .map { row ->
                SupabaseRoom(
                    id = row.string("id"),
                    communityId = row.string("community_id"),
                    name = row.string("name"),
                    type = row.string("room_type"),
                    isDirect = row.booleanOrFalse("is_direct"),
                    dmKey = row.stringOrNull("dm_key")
                )
            }
        val rooms = withLastActivity(baseRooms)
        val dmRooms = rooms.filter { it.isDirect }
        val otherIds = dmRooms.mapNotNull { room ->
            room.dmKey?.split(':')?.firstOrNull { it.isNotBlank() && it != me }
        }.toSet()
        val profiles = if (otherIds.isEmpty()) emptyMap() else supabaseClient.postgrest["profiles"]
            .select { filter { isIn("id", otherIds.toList()) } }
            .decodeList<JsonObject>()
            .associate { it.string("id") to it.string("username") }
        rooms.map { room ->
            if (!room.isDirect) return@map room
            val otherId = room.dmKey?.split(':')?.firstOrNull { it.isNotBlank() && it != me }
            val name = otherId?.let { profiles[it] }?.takeIf { it.isNotBlank() } ?: room.name
            room.copy(name = name)
        }.sortedByDescending { it.lastActivityAt ?: 0L }
    }

    // Attach each room's newest message (time + short preview) so lists can
    // order by recent activity. Best-effort: rooms without messages or on
    // query failure keep nulls and sort last.
    private suspend fun withLastActivity(rooms: List<SupabaseRoom>): List<SupabaseRoom> {
        if (rooms.isEmpty()) return rooms
        return runCatching {
            val ids = rooms.map { it.id }
            val rows = supabaseClient.postgrest["messages"]
                .select {
                    filter { isIn("room_id", ids) }
                    order("created_at", Order.DESCENDING)
                    limit(500)
                }
                .decodeList<JsonObject>()
            val newest = rows.groupBy { it.string("room_id") }
                .mapValues { (_, list) -> list.first() }
            rooms.map { room ->
                val last = newest[room.id] ?: return@map room
                val at = last.stringOrNull("created_at")?.let {
                    runCatching { Instant.parse(it).toEpochMilli() }.getOrNull()
                }
                val preview = last.stringOrNull("body")?.trim()?.take(80)
                room.copy(lastActivityAt = at, lastMessagePreview = preview?.takeIf { it.isNotBlank() })
            }
        }.getOrDefault(rooms)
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

    suspend fun createRoom(name: String, communityId: String, roomType: String = "TEXT"): String = dbCall {
        supabaseClient.postgrest.rpc(
            "create_room",
            buildJsonObject {
                put("p_name", name)
                put("p_community_id", communityId)
                put("p_room_type", roomType)
            }
        ).decodeAs<String>()
    }

    suspend fun getMessages(roomId: String): List<SupabaseMessage> = withOpLog("messages.fetch") {
        dbCall {
            retryTransientReads {
                supabaseClient.postgrest.rpc(
                    "get_room_messages",
                    buildJsonObject {
                        put("p_room_id", roomId)
                        put("p_limit", 100)
                    }
                ).decodeList<JsonObject>().map(::toSupabaseMessage)
            }
        }
    }

    suspend fun getMessagesPage(roomId: String, beforeMillis: Long?, limit: Int): List<SupabaseMessage> = withOpLog("messages.fetch_page") { try {
        dbCall {
            supabaseClient.postgrest.rpc(
                "get_room_messages_page",
                buildJsonObject {
                    put("p_room_id", roomId)
                    if (beforeMillis != null) put("p_before", Instant.ofEpochMilli(beforeMillis).toString()) else put("p_before", JsonNull)
                    put("p_limit", limit)
                }
            ).decodeList<JsonObject>().map(::toSupabaseMessage)
        }
    } catch (e: SupabaseAuthException) {
        if (!e.isMissingPageRpc()) throw e
        // Older deployments without the page RPC: page within the latest window.
        getMessages(roomId)
            .filter { beforeMillis == null || it.createdAt < beforeMillis }
            .takeLast(limit)
    } }

    suspend fun markRoomSeen(roomId: String) = dbCall {
        supabaseClient.postgrest.rpc(
            function = "mark_room_seen",
            parameters = buildJsonObject { put("p_room", roomId) }
        )
        Unit
    }

    suspend fun getReceiptSummary(roomId: String, messageIds: List<String>): List<Pair<String, Pair<Int, Long?>>> = dbCall {
        if (messageIds.isEmpty()) return@dbCall emptyList()
        supabaseClient.postgrest.rpc(
            function = "get_receipt_summary",
            parameters = buildJsonObject {
                put("p_room", roomId)
                put("p_message_ids", kotlinx.serialization.json.JsonArray(messageIds.map { kotlinx.serialization.json.JsonPrimitive(it) }))
            }
        ).decodeList<JsonObject>().map { row ->
            val id = row.string("message_id")
            val count = row["seen_count"]?.jsonPrimitive?.content?.toIntOrNull() ?: 0
            val last = row.stringOrNull("last_seen_at")?.let {
                runCatching { Instant.parse(it).toEpochMilli() }.getOrNull()
            }
            id to (count to last)
        }
    }

    suspend fun getMessageViewers(messageId: String): List<JsonObject> = dbCall {
        supabaseClient.postgrest.rpc(
            function = "get_message_receipts",
            parameters = buildJsonObject { put("p_message", messageId) }
        ).decodeList<JsonObject>()
    }

    suspend fun markRoomRead(roomId: String, messageId: String) = dbCall {
        supabaseClient.postgrest.rpc(
            function = "mark_room_read",
            parameters = buildJsonObject {
                put("p_room", roomId)
                put("p_message_id", messageId)
            }
        )
        Unit
    }

    suspend fun setMessageReaction(messageId: String, emoji: String?) = dbCall {
        supabaseClient.postgrest.rpc(
            function = "set_message_reaction",
            parameters = buildJsonObject {
                put("p_message", messageId)
                if (emoji == null) put("p_emoji", JsonNull) else put("p_emoji", emoji)
            }
        )
        Unit
    }

    suspend fun getMessageReactions(messageIds: List<String>): Map<String, List<Pair<String, String>>> = dbCall {
        if (messageIds.isEmpty()) return@dbCall emptyMap()
        supabaseClient.postgrest["message_reactions"]
            .select { filter { isIn("message_id", messageIds) } }
            .decodeList<JsonObject>()
            .groupBy { it.string("message_id") }
            .mapValues { (_, rows) ->
                rows.map { it.string("user_id") to it.string("emoji") }
            }
    }

    fun observeMessages(roomId: String): Flow<List<SupabaseMessage>> = callbackFlow {
        val channel = supabaseClient.channel("room-messages-$roomId")
        val inserts = channel.postgresChangeFlow<PostgresAction.Insert>(schema = "public") {
            table = "messages"
            filter("room_id", FilterOperator.EQ, roomId)
        }
        val updates = channel.postgresChangeFlow<PostgresAction.Update>(schema = "public") {
            table = "messages"
            filter("room_id", FilterOperator.EQ, roomId)
        }
        var messages = emptyList<SupabaseMessage>()
        val jobs = mutableListOf<Job>()

        fun publish(incoming: List<SupabaseMessage>) {
            messages = mergeMessages(messages, incoming)
            trySend(messages)
        }
        try {
            jobs += inserts.map { toSupabaseMessage(it.record) }.onEach { publish(listOf(it)) }.launchIn(this)
            jobs += updates.map { toSupabaseMessage(it.record) }.onEach { publish(listOf(it)) }.launchIn(this)
            channel.subscribe()
            publish(getMessages(roomId))
            awaitClose { jobs.forEach { it.cancel() } }
        } finally {
            jobs.forEach { it.cancel() }
            channel.unsubscribe()
        }
    }

    // Typing indicators: one broadcast channel per room, shared between the
    // send and receive paths while a thread is open. Payloads carry only the
    // sender id + display name (no content). Note: Supabase broadcast
    // channels are not RLS-protected, so any signed-in client that knows the
    // room id could join — accepted MVP risk for a presence-only signal.
    private val typingChannels = mutableMapOf<String, RealtimeChannel>()

    private fun typingChannel(roomId: String): RealtimeChannel = synchronized(typingChannels) {
        typingChannels.getOrPut(roomId) { supabaseClient.channel("typing-$roomId") }
    }

    suspend fun broadcastTyping(roomId: String, displayName: String) = dbCall {
        typingChannel(roomId).broadcast(
            "typing",
            buildJsonObject {
                put("user_id", currentUserId())
                put("name", displayName)
            }
        )
        Unit
    }

    fun typingEvents(roomId: String): Flow<JsonObject> = callbackFlow {
        val channel = typingChannel(roomId)
        val job = channel.broadcastFlow<JsonObject>("typing")
            .onEach { trySend(it) }
            .launchIn(this)
        try {
            channel.subscribe()
            awaitClose { job.cancel() }
        } finally {
            job.cancel()
        }
    }

    suspend fun leaveTyping(roomId: String) {
        val channel = synchronized(typingChannels) { typingChannels.remove(roomId) }
        runCatching { channel?.unsubscribe() }
    }

    suspend fun sendMessage(roomId: String, content: String, replyToMessageId: String? = null): SupabaseMessage = dbCall {
        supabaseClient.postgrest.rpc(
            "send_text_message",
            buildJsonObject {
                put("p_room_id", roomId)
                put("p_body", content)
                if (replyToMessageId != null) put("p_reply_to_message_id", replyToMessageId) else put("p_reply_to_message_id", JsonNull)
            }
        ).decodeSingle<JsonObject>().let(::toSupabaseMessage)
    }

    suspend fun editMessage(messageId: String, content: String): SupabaseMessage = dbCall {
        supabaseClient.postgrest.rpc(
            "edit_message",
            buildJsonObject {
                put("p_message_id", messageId)
                put("p_body", content)
            }
        ).decodeSingle<JsonObject>().let(::toSupabaseMessage)
    }

    suspend fun unsendMessage(messageId: String): SupabaseMessage = dbCall {
        supabaseClient.postgrest.rpc(
            "unsend_message",
            buildJsonObject { put("p_message_id", messageId) }
        ).decodeSingle<JsonObject>().let(::toSupabaseMessage)
    }

    suspend fun sendMediaMessage(
        roomId: String,
        messageType: String,
        body: String = "",
        mediaPath: String? = null,
        mediaMime: String? = null,
        mediaSizeBytes: Long? = null,
        mediaDurationMs: Int? = null,
        viewLimit: Int = 0,
        payload: JsonObject = buildJsonObject {}
    ): SupabaseMessage = dbCall {
        supabaseClient.postgrest.rpc(
            "send_media_message",
            buildJsonObject {
                put("p_room_id", roomId)
                put("p_message_type", messageType)
                put("p_body", body)
                if (mediaPath != null) put("p_media_path", mediaPath) else put("p_media_path", JsonNull)
                if (mediaMime != null) put("p_media_mime", mediaMime) else put("p_media_mime", JsonNull)
                if (mediaSizeBytes != null) put("p_media_size_bytes", mediaSizeBytes) else put("p_media_size_bytes", JsonNull)
                if (mediaDurationMs != null) put("p_media_duration_ms", mediaDurationMs) else put("p_media_duration_ms", JsonNull)
                put("p_view_limit", viewLimit)
                put("p_payload", payload)
            }
        ).decodeSingle<JsonObject>().let(::toSupabaseMessage)
    }

    suspend fun consumeMessageView(messageId: String): Boolean = dbCall {
        val row = supabaseClient.postgrest.rpc(
            "consume_message_view",
            buildJsonObject { put("p_message_id", messageId) }
        ).decodeSingle<JsonObject>()
        row["allowed"]?.jsonPrimitive?.content?.toBooleanStrictOrNull() ?: false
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
        createdAt = Instant.parse(row.string("created_at")).toEpochMilli(),
        type = row.stringOrNull("message_type") ?: "TEXT",
        mediaPath = row.stringOrNull("media_path"),
        mediaMime = row.stringOrNull("media_mime"),
        mediaDurationMs = row.intOrNull("media_duration_ms"),
        viewLimit = row.intOrNull("view_limit") ?: 0,
        myViewCount = row.intOrNull("my_view_count") ?: 0,
        payloadJson = row["payload"]?.toString()?.takeIf { it != "null" } ?: "{}",
        replyToMessageId = row.stringOrNull("reply_to_message_id"),
        editedAt = row.stringOrNull("edited_at")?.let { Instant.parse(it).toEpochMilli() },
        deletedAt = row.stringOrNull("deleted_at")?.let { Instant.parse(it).toEpochMilli() }
    )

    private fun JsonObject.string(key: String): String =
        this[key]?.jsonPrimitive?.content ?: error("Missing column: $key")

    private fun JsonObject.stringOrNull(key: String): String? =
        this[key]?.takeIf { it !is JsonNull }?.jsonPrimitive?.contentOrNull

    private fun JsonObject.intOrNull(key: String): Int? =
        this[key]?.takeIf { it !is JsonNull }?.jsonPrimitive?.contentOrNull?.toIntOrNull()

    private fun JsonObject.booleanOrFalse(key: String): Boolean =
        this[key]?.takeIf { it !is JsonNull }?.jsonPrimitive?.contentOrNull?.toBooleanStrictOrNull() ?: false

    private fun SupabaseAuthException.isMissingPageRpc(): Boolean =
        listOfNotNull(serverMessage, message, cause?.message)
            .joinToString(" ")
            .lowercase()
            .let { "pgrst202" in it || "schema cache" in it || "could not find the function" in it || "get_room_messages_page" in it }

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




