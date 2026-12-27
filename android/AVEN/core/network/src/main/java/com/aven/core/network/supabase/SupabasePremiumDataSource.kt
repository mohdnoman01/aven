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
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

class SupabasePremiumDataSource @Inject constructor(
    private val supabaseClient: SupabaseClient
) {
    suspend fun hasEntitlement(entitlementKey: String): Boolean = dbCall {
        supabaseClient.postgrest.rpc(
            function = "has_entitlement",
            parameters = buildJsonObject { put("p_key", entitlementKey) }
        ).decodeAs<Boolean>()
    }

    suspend fun getActiveEntitlementKeys(): List<String> = dbCall {
        supabaseClient.postgrest.rpc(function = "get_my_entitlements")
            .decodeList<JsonObject>()
            .filter { it["is_active"]?.jsonPrimitive?.content?.toBooleanStrictOrNull() == true }
            .mapNotNull { it["entitlement_key"]?.takeIf { e -> e !is JsonNull }?.jsonPrimitive?.contentOrNull }
    }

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
