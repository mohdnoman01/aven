package com.aven.core.network.supabase

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.exceptions.HttpRequestException
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.gotrue.auth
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

data class SupabaseNotificationRow(
    val id: String,
    val recipientId: String,
    val actorId: String?,
    val notificationType: String,
    val entityType: String?,
    val entityId: String?,
    val roomId: String?,
    val roomName: String?,
    val communityId: String?,
    val isRead: Boolean,
    val createdAt: Long,
    val actorUsername: String?,
    val actorDisplayName: String?,
    val actorAvatarUrl: String?
)

data class SupabaseNotificationPreferencesRow(
    val quietStartMinUtc: Int?,
    val quietEndMinUtc: Int?,
    val digestEnabled: Boolean
)

class SupabaseNotificationDataSource @Inject constructor(
    private val supabaseClient: SupabaseClient
) {
    suspend fun getNotifications(limit: Int, beforeIso: String?): List<SupabaseNotificationRow> = dbCall {
        supabaseClient.postgrest.rpc(
            function = "get_notifications",
            parameters = buildJsonObject {
                put("p_limit", limit)
                if (beforeIso == null) put("p_before", JsonNull) else put("p_before", beforeIso)
            }
        ).decodeList<JsonObject>().map { row ->
            SupabaseNotificationRow(
                id = row.string("id"),
                recipientId = row.stringOrNull("recipient_id") ?: "",
                actorId = row.stringOrNull("actor_id"),
                notificationType = row.stringOrNull("notification_type") ?: "",
                entityType = row.stringOrNull("entity_type"),
                entityId = row.stringOrNull("entity_id"),
                roomId = row.stringOrNull("room_id"),
                roomName = row.stringOrNull("room_name"),
                communityId = row.stringOrNull("community_id"),
                isRead = row["is_read"]?.jsonPrimitive?.content?.toBooleanStrictOrNull() ?: false,
                createdAt = row.stringOrNull("created_at")?.let {
                    runCatching { Instant.parse(it).toEpochMilli() }.getOrNull()
                } ?: 0L,
                actorUsername = row.stringOrNull("actor_username"),
                actorDisplayName = row.stringOrNull("actor_display_name"),
                actorAvatarUrl = row.stringOrNull("actor_avatar_url")
            )
        }
    }

    suspend fun markRead(notificationId: String) = dbCall {
        supabaseClient.postgrest.rpc(
            function = "mark_notification_read",
            parameters = buildJsonObject { put("p_id", notificationId) }
        )
        Unit
    }

    suspend fun markAllRead() = dbCall {
        supabaseClient.postgrest.rpc(function = "mark_all_notifications_read")
        Unit
    }

    suspend fun getPreferences(): SupabaseNotificationPreferencesRow = dbCall {
        val me = currentUserId()
        val row = supabaseClient.postgrest["user_notification_preferences"]
            .select {
                filter { eq("user_id", me) }
                limit(1L)
            }
            .decodeList<JsonObject>()
            .firstOrNull()
            ?: return@dbCall SupabaseNotificationPreferencesRow(null, null, true)
        SupabaseNotificationPreferencesRow(
            quietStartMinUtc = row["quiet_start_min"]?.jsonPrimitive?.content?.toIntOrNull(),
            quietEndMinUtc = row["quiet_end_min"]?.jsonPrimitive?.content?.toIntOrNull(),
            digestEnabled = row["digest_enabled"]?.jsonPrimitive?.content?.toBooleanStrictOrNull() ?: true
        )
    }

    suspend fun savePreferences(row: SupabaseNotificationPreferencesRow) = dbCall {
        val me = currentUserId()
        supabaseClient.postgrest["user_notification_preferences"].upsert(
            buildJsonObject {
                put("user_id", me)
                if (row.quietStartMinUtc == null) put("quiet_start_min", JsonNull) else put("quiet_start_min", row.quietStartMinUtc)
                if (row.quietEndMinUtc == null) put("quiet_end_min", JsonNull) else put("quiet_end_min", row.quietEndMinUtc)
                put("digest_enabled", row.digestEnabled)
                put("updated_at", Instant.now().toString())
            },
            onConflict = "user_id"
        )
        Unit
    }

    private suspend fun currentUserId(): String =
        supabaseClient.auth.currentUserOrNull()?.id
            ?: throw SupabaseAuthException(null, "No authenticated user.")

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
