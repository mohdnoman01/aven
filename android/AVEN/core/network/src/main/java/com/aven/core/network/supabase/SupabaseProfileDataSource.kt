package com.aven.core.network.supabase

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.exceptions.HttpRequestException
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.gotrue.auth
import io.github.jan.supabase.postgrest.postgrest
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

data class SupabaseProfile(
    val id: String,
    val email: String?,
    val username: String,
    val bio: String?,
    val avatarUrl: String? = null,
    val isPrivate: Boolean = false
)

class SupabaseProfileDataSource @Inject constructor(
    private val supabaseClient: SupabaseClient
) {
    suspend fun getCurrentProfile(): SupabaseProfile = dbCall {
        val userId = currentUserId()
        val row = supabaseClient.postgrest["profiles"]
            .select {
                filter { eq("id", userId) }
                limit(1)
            }
            .decodeList<JsonObject>()
            .firstOrNull()
            ?: throw SupabaseAuthException(null, "Profile not found.")

        SupabaseProfile(
            id = row.string("id"),
            email = supabaseClient.auth.currentUserOrNull()?.email,
            username = row.string("username"),
            bio = row.stringOrNull("bio"),
            avatarUrl = row.stringOrNull("avatar_url"),
            isPrivate = row["is_private"]?.jsonPrimitive?.content?.toBoolean() ?: false
        )
    }

    suspend fun updateUsername(username: String): Unit = dbCall {
        supabaseClient.postgrest["profiles"].update(
            buildJsonObject {
                put("username", username)
                put("display_name", username)
            }
        ) {
            filter { eq("id", currentUserId()) }
        }
        Unit
    }

    suspend fun updatePrivacy(isPrivate: Boolean): Unit = dbCall {
        supabaseClient.postgrest["profiles"].update(
            buildJsonObject { put("is_private", isPrivate) }
        ) {
            filter { eq("id", currentUserId()) }
        }
        Unit
    }

    suspend fun updateAvatarUrl(url: String): Unit = dbCall {
        supabaseClient.postgrest["profiles"].update(
            buildJsonObject { put("avatar_url", url) }
        ) {
            filter { eq("id", currentUserId()) }
        }
        Unit
    }

    suspend fun updateBio(bio: String): Unit = dbCall {
        supabaseClient.postgrest["profiles"].update(
            buildJsonObject { put("bio", bio) }
        ) {
            filter { eq("id", currentUserId()) }
        }
        Unit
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
