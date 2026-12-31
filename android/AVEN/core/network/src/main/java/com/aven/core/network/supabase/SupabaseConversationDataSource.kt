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
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

data class SupabaseConversation(
    val roomId: String,
    val kind: String,
    val name: String,
    val avatarPath: String?,
    val peerId: String?,
    val peerUsername: String?,
    val peerDisplayName: String?,
    val peerAvatarUrl: String?,
    val lastMessagePreview: String?,
    val lastMessageAt: Long?,
    val unreadCount: Int,
    val muted: Boolean,
    val notifyLevel: String
)

class SupabaseConversationDataSource @Inject constructor(
    private val supabaseClient: SupabaseClient
) {
    suspend fun getConversations(kind: String?, limit: Int): List<SupabaseConversation> = dbCall {
        retryTransientReads {
        supabaseClient.postgrest.rpc(
            function = "get_my_conversations",
            parameters = buildJsonObject {
                if (kind.isNullOrBlank()) put("p_kind", JsonNull) else put("p_kind", kind)
                put("p_limit", limit)
            }
        ).decodeList<JsonObject>().map { row ->
            SupabaseConversation(
                roomId = row.string("room_id"),
                kind = row.stringOrNull("kind") ?: "ROOM",
                name = row.stringOrNull("name") ?: "",
                avatarPath = row.stringOrNull("avatar_path")?.takeIf { it.isNotBlank() },
                peerId = row.stringOrNull("peer_id"),
                peerUsername = row.stringOrNull("peer_username"),
                peerDisplayName = row.stringOrNull("peer_display_name"),
                peerAvatarUrl = row.stringOrNull("peer_avatar_url"),
                lastMessagePreview = row.stringOrNull("last_message_preview"),
                lastMessageAt = row.stringOrNull("last_message_at")?.let {
                    runCatching { Instant.parse(it).toEpochMilli() }.getOrNull()
                },
                unreadCount = row["unread_count"]?.jsonPrimitive?.content?.toIntOrNull() ?: 0,
                muted = row["muted"]?.jsonPrimitive?.content?.toBoolean() ?: false,
                notifyLevel = row.stringOrNull("notify_level") ?: "REPLIES"
            )
        }
        }
    }

    private fun JsonObject.string(key: String): String =
        this[key]?.jsonPrimitive?.content ?: error("Missing column: $key")

    private fun JsonObject.stringOrNull(key: String): String? =
        this[key]?.takeIf { it !is JsonNull }?.jsonPrimitive?.contentOrNull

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
