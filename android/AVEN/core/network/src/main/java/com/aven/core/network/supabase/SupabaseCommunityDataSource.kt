package com.aven.core.network.supabase

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.exceptions.HttpRequestException
import io.github.jan.supabase.exceptions.RestException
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

data class SupabaseCommunity(
    val id: String,
    val name: String,
    val description: String?,
    val visibility: String
)

class SupabaseCommunityDataSource @Inject constructor(
    private val supabaseClient: SupabaseClient
) {
    suspend fun getCommunities(): List<SupabaseCommunity> = dbCall {
        supabaseClient.postgrest["communities"]
            .select {
                order("name", Order.ASCENDING)
                limit(200)
            }
            .decodeList<JsonObject>()
            .map { row ->
                SupabaseCommunity(
                    id = row.string("id"),
                    name = row.string("name"),
                    description = row["description"]?.jsonPrimitive?.content,
                    visibility = row["visibility"]?.jsonPrimitive?.content ?: "PUBLIC"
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

    suspend fun leaveCommunity(communityId: String) = dbCall {
        supabaseClient.postgrest.rpc(
            function = "leave_community",
            parameters = buildJsonObject { put("p_community_id", communityId) }
        )
        Unit
    }

    suspend fun createCommunity(name: String, interestId: String?): String = dbCall {
        supabaseClient.postgrest.rpc(
            function = "create_community",
            parameters = buildJsonObject {
                put("p_name", name)
                if (interestId != null) put("p_interest_id", interestId) else put("p_interest_id", JsonNull)
            }
        ).decodeAs<String>()
    }

    private fun JsonObject.string(key: String): String =
        this[key]?.jsonPrimitive?.content ?: error("Missing column: $key")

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
