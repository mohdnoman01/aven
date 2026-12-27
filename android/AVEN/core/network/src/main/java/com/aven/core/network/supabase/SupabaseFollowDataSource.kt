package com.aven.core.network.supabase

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.exceptions.HttpRequestException
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.gotrue.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Count
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

data class FollowCounts(
    val followers: Int,
    val following: Int
)

class SupabaseFollowDataSource @Inject constructor(
    private val supabaseClient: SupabaseClient
) {
    suspend fun isFollowing(targetUserId: String): Boolean = dbCall {
        supabaseClient.postgrest["follows"].select(head = true) {
            count(Count.EXACT)
            filter {
                eq("follower_id", currentUserId())
                eq("following_id", targetUserId)
                eq("status", "accepted")
            }
        }.countOrNull()?.toInt()?.let { it > 0 } ?: false
    }

    suspend fun getCounts(userId: String): FollowCounts = dbCall {
        val followers = supabaseClient.postgrest["follows"].select(head = true) {
            count(Count.EXACT)
            filter { eq("following_id", userId); eq("status", "accepted") }
        }.countOrNull()?.toInt() ?: 0
        val following = supabaseClient.postgrest["follows"].select(head = true) {
            count(Count.EXACT)
            filter { eq("follower_id", userId); eq("status", "accepted") }
        }.countOrNull()?.toInt() ?: 0
        FollowCounts(followers = followers, following = following)
    }

    suspend fun getFollowingIds(): Set<String> = dbCall {
        val me = currentUserId()
        supabaseClient.postgrest["follows"]
            .select {
                filter { eq("follower_id", me); eq("status", "accepted") }
                limit(1000)
            }
            .decodeList<JsonObject>()
            .mapNotNull { it["following_id"]?.jsonPrimitive?.content }
            .toSet()
    }

    suspend fun follow(targetUserId: String) = dbCall {
        val me = currentUserId()
        val target = supabaseClient.postgrest["profiles"]
            .select { filter { eq("id", targetUserId) }; limit(1) }
            .decodeList<JsonObject>()
            .firstOrNull()
        val status = if (target?.get("is_private")?.jsonPrimitive?.content?.toBoolean() == true) "pending" else "accepted"
        supabaseClient.postgrest["follows"].upsert(
            buildJsonObject {
                put("follower_id", me)
                put("following_id", targetUserId)
                put("status", status)
            },
            onConflict = "follower_id,following_id",
            ignoreDuplicates = true
        )
        Unit
    }

    suspend fun getPendingFollowerIds(): Set<String> = dbCall {
        val me = currentUserId()
        supabaseClient.postgrest["follows"]
            .select {
                filter { eq("following_id", me); eq("status", "pending") }
                limit(200)
            }
            .decodeList<JsonObject>()
            .mapNotNull { it["follower_id"]?.jsonPrimitive?.content }
            .toSet()
    }

    suspend fun respondToFollowRequest(followerId: String, accept: Boolean) = dbCall {
        val me = currentUserId()
        if (accept) {
            supabaseClient.postgrest["follows"].update(
                buildJsonObject { put("status", "accepted") }
            ) {
                filter { eq("follower_id", followerId); eq("following_id", me); eq("status", "pending") }
            }
        } else {
            supabaseClient.postgrest["follows"].delete {
                filter { eq("follower_id", followerId); eq("following_id", me) }
            }
        }
        Unit
    }

    suspend fun unfollow(targetUserId: String) = dbCall {
        supabaseClient.postgrest["follows"].delete {
            filter {
                eq("follower_id", currentUserId())
                eq("following_id", targetUserId)
            }
        }
        Unit
    }

    private suspend fun currentUserId(): String =
        supabaseClient.auth.currentUserOrNull()?.id
            ?: throw SupabaseAuthException(null, "No authenticated user.")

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
