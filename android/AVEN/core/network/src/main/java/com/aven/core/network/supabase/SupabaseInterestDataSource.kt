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
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

data class SupabaseInterest(
    val id: String,
    val label: String
)

data class SupabaseProfileSuggestion(
    val id: String,
    val username: String,
    val bio: String?,
    val sharedInterestCount: Int,
    val avatarUrl: String? = null
)

class SupabaseInterestDataSource @Inject constructor(
    private val supabaseClient: SupabaseClient
) {
    suspend fun getInterests(): List<SupabaseInterest> = dbCall {
        supabaseClient.postgrest["interests"]
            .select {
                order("label", Order.ASCENDING)
                limit(500)
            }
            .decodeList<JsonObject>()
            .map { row ->
                SupabaseInterest(
                    id = row.string("id"),
                    label = row.string("label")
                )
            }
    }

    suspend fun getMyInterestIds(): List<String> = dbCall {
        supabaseClient.postgrest["profile_interests"]
            .select { filter { eq("profile_id", currentUserId()) } }
            .decodeList<JsonObject>()
            .map { it.string("interest_id") }
    }

    suspend fun setMyInterests(interestIds: List<String>) = dbCall {
        val ids = interestIds.distinct().take(8)
        supabaseClient.postgrest.rpc(
            function = "set_my_interests",
            parameters = buildJsonObject {
                put("p_interest_ids", JsonArray(ids.map(::JsonPrimitive)))
            }
        )
        Unit
    }

    suspend fun getProfileSuggestions(limit: Int): List<SupabaseProfileSuggestion> = dbCall {
        supabaseClient.postgrest.rpc(
            function = "get_profile_suggestions",
            parameters = buildJsonObject { put("p_limit", limit) }
        ).decodeAs<List<JsonObject>>().map { row ->
            SupabaseProfileSuggestion(
                id = row.string("id"),
                username = row.string("username"),
                bio = row.stringOrNull("bio"),
                sharedInterestCount = row["shared_interest_count"]?.jsonPrimitive?.content?.toIntOrNull() ?: 0,
                avatarUrl = row.stringOrNull("avatar_url")
            )
        }
    }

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
