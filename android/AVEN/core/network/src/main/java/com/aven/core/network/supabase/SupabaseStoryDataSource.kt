package com.aven.core.network.supabase

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.exceptions.HttpRequestException
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.gotrue.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.storage.storage
import java.io.IOException
import java.time.Instant
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlin.time.Duration.Companion.minutes

data class SupabaseStory(
    val id: String,
    val authorId: String,
    val authorUsername: String?,
    val authorDisplayName: String?,
    val authorAvatarUrl: String?,
    val mediaPath: String,
    val mediaUrl: String?,
    val createdAt: Long,
    val expiresAt: Long,
    val isMine: Boolean,
    val isViewed: Boolean
)

/**
 * Stories over the existing `stories` table + private `stories` bucket.
 * Expired rows are filtered server-side on every read; signed URLs are
 * minted only for rows the caller may already see under RLS.
 */
class SupabaseStoryDataSource @Inject constructor(
    private val supabaseClient: SupabaseClient
) {

    suspend fun getActiveStories(): List<SupabaseStory> = dbCall {
        val me = currentUserId()
        val nowIso = Instant.now().toString()
        val rows = supabaseClient.postgrest["stories"]
            .select {
                filter {
                    gt("expires_at", nowIso)
                }
                order("created_at", Order.DESCENDING)
                limit(60)
            }
            .decodeList<JsonObject>()
        if (rows.isEmpty()) return@dbCall emptyList()

        val authorIds = rows.mapNotNull { it.stringOrNull("user_id") }.toSet()
        val profiles = profilesFor(authorIds)
        val viewedIds = viewedStoryIds(me, rows.mapNotNull { it.stringOrNull("id") })

        rows.map { row ->
            val authorId = row.string("user_id")
            val path = row.string("media_path")
            val profile = profiles[authorId]
            SupabaseStory(
                id = row.string("id"),
                authorId = authorId,
                authorUsername = profile?.first,
                authorDisplayName = profile?.second,
                authorAvatarUrl = profile?.third,
                mediaPath = path,
                mediaUrl = signedStoryUrl(path),
                createdAt = row.epoch("created_at"),
                expiresAt = row.epoch("expires_at"),
                isMine = authorId == me,
                isViewed = row.string("id") in viewedIds
            )
        }.sortedWith(compareByDescending<SupabaseStory> { it.isMine }.thenByDescending { it.createdAt })
    }

    suspend fun createStory(bytes: ByteArray): SupabaseStory = dbCall {
        val me = currentUserId()
        val filename = "${UUID.randomUUID()}.jpg"
        val path = "$me/$filename"
        val bucket = supabaseClient.storage.from("stories")
        bucket.upload(path, bytes, upsert = false)
        val newId = UUID.randomUUID().toString()
        val row = supabaseClient.postgrest["stories"]
            .insert(
                buildJsonObject {
                    put("id", newId)
                    put("user_id", me)
                    put("audience", "friends")
                    put("media_path", path)
                }
            ) { select() }
            .decodeList<JsonObject>()
            .firstOrNull() ?: error("Insert returned no row")
        SupabaseStory(
            id = row.string("id"),
            authorId = me,
            authorUsername = null,
            authorDisplayName = null,
            authorAvatarUrl = null,
            mediaPath = path,
            mediaUrl = signedStoryUrl(path),
            createdAt = row.epoch("created_at"),
            expiresAt = row.epoch("expires_at"),
            isMine = true,
            isViewed = true
        )
    }

    suspend fun deleteStory(storyId: String) = dbCall {
        supabaseClient.postgrest["stories"]
            .delete { filter { eq("id", storyId) } }
        Unit
    }

    suspend fun markViewed(storyId: String) = dbCall {
        val me = currentUserId()
        supabaseClient.postgrest["story_views"].upsert(
            JsonObject.scalars("story_id" to storyId, "user_id" to me),
            onConflict = "story_id,user_id"
        ) { }
        Unit
    }

    private suspend fun signedStoryUrl(path: String): String? =
        runCatching { supabaseClient.storage.from("stories").createSignedUrl(path, 30.minutes) }
            .getOrNull()

    private suspend fun viewedStoryIds(me: String, storyIds: List<String>): Set<String> {
        if (storyIds.isEmpty()) return emptySet()
        return runCatching {
            supabaseClient.postgrest["story_views"]
                .select {
                    filter { eq("user_id", me); isIn("story_id", storyIds) }
                    limit(200)
                }
                .decodeList<JsonObject>()
                .mapNotNull { it.stringOrNull("story_id") }
                .toSet()
        }.getOrDefault(emptySet())
    }

    private suspend fun profilesFor(
        ids: Set<String>
    ): Map<String, Triple<String?, String?, String?>> {
        if (ids.isEmpty()) return emptyMap()
        return runCatching {
            supabaseClient.postgrest["profiles"]
                .select {
                    filter { isIn("id", ids.toList()) }
                    limit(200)
                }
                .decodeList<JsonObject>()
                .associate { row ->
                    val id = row.stringOrNull("id") ?: ""
                    id to Triple(
                        row.stringOrNull("username"),
                        row.stringOrNull("display_name"),
                        row.stringOrNull("avatar_url")
                    )
                }
        }.getOrDefault(emptyMap())
    }

    private suspend fun currentUserId(): String =
        supabaseClient.auth.currentUserOrNull()?.id
            ?: throw SupabaseAuthException(null, "No authenticated user.")

    private fun JsonObject.string(key: String): String =
        this[key]?.jsonPrimitive?.content ?: error("Missing column: $key")

    private fun JsonObject.stringOrNull(key: String): String? =
        this[key]?.takeIf { it !is JsonNull }?.jsonPrimitive?.contentOrNull

    private fun JsonObject.epoch(key: String): Long =
        stringOrNull(key)?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() } ?: 0L

    private fun JsonObject.Companion.scalars(vararg pairs: Pair<String, String>): JsonObject =
        JsonObject(pairs.associate { (k, v) -> k to kotlinx.serialization.json.JsonPrimitive(v) })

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
