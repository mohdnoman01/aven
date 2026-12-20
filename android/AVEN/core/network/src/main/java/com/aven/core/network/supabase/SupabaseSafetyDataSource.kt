package com.aven.core.network.supabase

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.exceptions.HttpRequestException
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

data class SupabaseBlockedUser(
    val id: String,
    val username: String,
    val displayName: String,
    val avatarUrl: String?
)

class SupabaseSafetyDataSource @Inject constructor(
    private val supabaseClient: SupabaseClient
) {
    suspend fun blockUser(userId: String) = dbCall {
        supabaseClient.postgrest.rpc(
            function = "block_user",
            parameters = buildJsonObject { put("p_user", userId) }
        )
        Unit
    }

    suspend fun unblockUser(userId: String) = dbCall {
        supabaseClient.postgrest.rpc(
            function = "unblock_user",
            parameters = buildJsonObject { put("p_user", userId) }
        )
        Unit
    }

    suspend fun getBlockedUsers(): List<SupabaseBlockedUser> = dbCall {
        supabaseClient.postgrest.rpc(
            function = "get_blocked_users",
            parameters = buildJsonObject {}
        ).decodeList<JsonObject>().map { row ->
            SupabaseBlockedUser(
                id = row.string("id"),
                username = row.string("username"),
                displayName = row.stringOrNull("display_name") ?: row.string("username"),
                avatarUrl = row.stringOrNull("avatar_url")
            )
        }
    }

    suspend fun isBlockedBetween(a: String, b: String): Boolean = dbCall {
        supabaseClient.postgrest.rpc(
            function = "is_blocked_between",
            parameters = buildJsonObject {
                put("a", a)
                put("b", b)
            }
        ).decodeAs<Boolean>()
    }

    suspend fun reportContent(
        targetType: String,
        targetId: String,
        reason: String,
        details: String?
    ) = dbCall {
        supabaseClient.postgrest.rpc(
            function = "report_content",
            parameters = buildJsonObject {
                put("p_target_type", targetType)
                put("p_target_id", targetId)
                put("p_reason", reason)
                if (details.isNullOrBlank()) put("p_details", JsonNull) else put("p_details", details.trim().take(500))
            }
        )
        Unit
    }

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
