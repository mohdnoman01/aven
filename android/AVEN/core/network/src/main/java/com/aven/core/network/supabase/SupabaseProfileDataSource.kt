package com.aven.core.network.supabase

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.exceptions.HttpRequestException
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.gotrue.auth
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

data class SupabaseProfile(
    val id: String,
    val email: String?,
    val username: String,
    val bio: String?,
    val avatarUrl: String? = null,
    val isPrivate: Boolean = false,
    val showSeen: Boolean = true
)

data class SupabasePublicProfile(
    val id: String,
    val username: String,
    val displayName: String,
    val avatarUrl: String?,
    val bio: String?,
    val interests: List<String>,
    val friendshipState: String,
    val followState: String,
    val mutualFriendsCount: Int,
    val mutualFriendsSample: List<String>,
    val isPrivate: Boolean,
    val friendshipId: String?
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
            isPrivate = row["is_private"]?.jsonPrimitive?.content?.toBoolean() ?: false,
            showSeen = row["show_seen"]?.jsonPrimitive?.content?.toBoolean() ?: true
        )
    }

    suspend fun getPublicProfile(userId: String): SupabasePublicProfile? = dbCall {
        val row = supabaseClient.postgrest.rpc(
            function = "get_public_profile",
            parameters = buildJsonObject { put("p_user", userId) }
        ).decodeList<JsonObject>().firstOrNull() ?: return@dbCall null
        SupabasePublicProfile(
            id = row.string("id"),
            username = row.string("username"),
            displayName = row.stringOrNull("display_name") ?: row.string("username"),
            avatarUrl = row.stringOrNull("avatar_url"),
            bio = row.stringOrNull("bio"),
            interests = row.stringList("interests"),
            friendshipState = row.stringOrNull("friendship_state") ?: "none",
            followState = row.stringOrNull("follow_state") ?: "none",
            mutualFriendsCount = row["mutual_friends_count"]?.jsonPrimitive?.content?.toIntOrNull() ?: 0,
            mutualFriendsSample = row.stringList("mutual_friends_sample"),
            isPrivate = row["is_private"]?.jsonPrimitive?.content?.toBoolean() ?: false,
            friendshipId = row.stringOrNull("friendship_id")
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

    suspend fun updateShowSeen(showSeen: Boolean): Unit = dbCall {
        supabaseClient.postgrest["profiles"].update(
            buildJsonObject { put("show_seen", showSeen) }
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

    private fun JsonObject.stringList(key: String): List<String> =
        (this[key] as? kotlinx.serialization.json.JsonArray)
            ?.mapNotNull { it.jsonPrimitive.contentOrNull }
            ?: emptyList()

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
