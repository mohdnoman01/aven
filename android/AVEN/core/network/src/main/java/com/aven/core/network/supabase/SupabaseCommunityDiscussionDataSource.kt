package com.aven.core.network.supabase

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.exceptions.HttpRequestException
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.gotrue.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.postgrest.rpc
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

data class SupabasePost(
    val id: String,
    val communityId: String,
    val authorId: String?,
    val authorUsername: String?,
    val authorDisplayName: String?,
    val title: String,
    val body: String,
    val postType: String,
    val isPinned: Boolean,
    val createdAtIso: String,
    val createdAt: Long,
    val updatedAt: Long
)

data class SupabasePostComment(
    val id: String,
    val postId: String,
    val authorId: String?,
    val authorUsername: String?,
    val authorDisplayName: String?,
    val parentCommentId: String?,
    val body: String,
    val createdAt: Long
)

data class SupabaseDiscussionStarter(
    val id: String,
    val communityId: String,
    val prompt: String,
    val createdBy: String?,
    val sortOrder: Int
)

data class SupabaseCommunityMemberRow(
    val userId: String,
    val username: String,
    val displayName: String,
    val avatarUrl: String?,
    val role: String,
    val status: String,
    val joinedAt: Long
)

data class SupabaseJoinedCommunity(
    val id: String,
    val name: String,
    val description: String?
)

class SupabaseCommunityDiscussionDataSource @Inject constructor(
    private val supabaseClient: SupabaseClient
) {
    suspend fun getJoinedCommunities(): List<SupabaseJoinedCommunity> = dbCall {
        val me = currentUserId()
        val memberships = supabaseClient.postgrest["community_members"]
            .select {
                filter { eq("user_id", me); eq("status", "ACTIVE") }
            }
            .decodeList<JsonObject>()
        val ids = memberships.mapNotNull { it.stringOrNull("community_id") }.distinct()
        if (ids.isEmpty()) return@dbCall emptyList()
        supabaseClient.postgrest["communities"]
            .select {
                filter { isIn("id", ids) }
                order("name", Order.ASCENDING)
            }
            .decodeList<JsonObject>()
            .map { row ->
                SupabaseJoinedCommunity(
                    id = row.string("id"),
                    name = row.stringOrNull("name") ?: row.string("id"),
                    description = row.stringOrNull("description")
                )
            }
    }

    suspend fun getPosts(communityId: String, beforeIso: String?, limit: Int): List<SupabasePost> = dbCall {
        val rows = supabaseClient.postgrest["community_posts"]
            .select {
                filter {
                    eq("community_id", communityId)
                    // Soft-deleted rows are excluded by the SELECT RLS policy.
                    if (beforeIso != null) lt("created_at", beforeIso)
                }
                order("is_pinned", Order.DESCENDING)
                order("created_at", Order.DESCENDING)
                limit(limit.toLong())
            }
            .decodeList<JsonObject>()
        val profiles = profilesFor(rows.mapNotNull { it.stringOrNull("author_id") }.toSet())
        rows.map { row ->
            val author = row.stringOrNull("author_id")?.let { profiles[it] }
            SupabasePost(
                id = row.string("id"),
                communityId = row.stringOrNull("community_id") ?: communityId,
                authorId = row.stringOrNull("author_id"),
                authorUsername = author?.first,
                authorDisplayName = author?.second,
                title = row.stringOrNull("title") ?: "",
                body = row.stringOrNull("body") ?: "",
                postType = row.stringOrNull("post_type") ?: "DISCUSSION",
                isPinned = row["is_pinned"]?.jsonPrimitive?.content?.toBooleanStrictOrNull() ?: false,
                createdAtIso = row.stringOrNull("created_at") ?: "",
                createdAt = row.epoch("created_at"),
                updatedAt = row.epoch("updated_at")
            )
        }
    }

    suspend fun createPost(communityId: String, title: String, body: String, postType: String): SupabasePost = dbCall {
        val id = UUID.randomUUID().toString()
        val row = supabaseClient.postgrest["community_posts"]
            .insert(
                buildJsonObject {
                    put("id", id)
                    put("community_id", communityId)
                    put("author_id", currentUserId())
                    put("title", title)
                    put("body", body)
                    put("post_type", postType)
                }
            ) { select() }
            .decodeList<JsonObject>()
            .firstOrNull() ?: error("Insert returned no row")
        val me = currentUserId()
        val profiles = profilesFor(setOf(me))
        row.toPost(profiles, communityId)
    }

    suspend fun editPost(postId: String, title: String, body: String, postType: String): SupabasePost = dbCall {
        val row = supabaseClient.postgrest["community_posts"]
            .update(
                buildJsonObject {
                    put("title", title)
                    put("body", body)
                    put("post_type", postType)
                }
            ) {
                filter { eq("id", postId) }
                select()
            }
            .decodeList<JsonObject>()
            .firstOrNull() ?: error("Post not found")
        row.toPost(profilesFor(setOfNotNull(row.stringOrNull("author_id"))), row.stringOrNull("community_id") ?: "")
    }

    suspend fun softDeletePost(postId: String) = dbCall {
        supabaseClient.postgrest["community_posts"].update(
            buildJsonObject { put("deleted_at", Instant.now().toString()) }
        ) {
            filter { eq("id", postId) }
        }
        Unit
    }

    suspend fun setPostPinned(postId: String, pinned: Boolean) = dbCall {
        supabaseClient.postgrest.rpc(
            function = "set_post_pinned",
            parameters = buildJsonObject {
                put("p_post", postId)
                put("p_pinned", pinned)
            }
        )
        Unit
    }

    suspend fun moderateDeletePost(postId: String) = dbCall {
        supabaseClient.postgrest.rpc(
            function = "moderate_delete_post",
            parameters = buildJsonObject { put("p_post", postId) }
        )
        Unit
    }

    suspend fun getComments(postId: String, limit: Int): List<SupabasePostComment> = dbCall {
        val rows = supabaseClient.postgrest["post_comments"]
            .select {
                filter { eq("post_id", postId) }
                order("created_at", Order.ASCENDING)
                limit(limit.toLong())
            }
            .decodeList<JsonObject>()
        val profiles = profilesFor(rows.mapNotNull { it.stringOrNull("author_id") }.toSet())
        rows.map { row ->
            val author = row.stringOrNull("author_id")?.let { profiles[it] }
            SupabasePostComment(
                id = row.string("id"),
                postId = row.stringOrNull("post_id") ?: postId,
                authorId = row.stringOrNull("author_id"),
                authorUsername = author?.first,
                authorDisplayName = author?.second,
                parentCommentId = row.stringOrNull("parent_comment_id"),
                body = row.stringOrNull("body") ?: "",
                createdAt = row.epoch("created_at")
            )
        }
    }

    suspend fun addComment(postId: String, body: String, parentCommentId: String?): SupabasePostComment = dbCall {
        val id = UUID.randomUUID().toString()
        val me = currentUserId()
        val row = supabaseClient.postgrest["post_comments"]
            .insert(
                buildJsonObject {
                    put("id", id)
                    put("post_id", postId)
                    put("author_id", me)
                    if (parentCommentId == null) put("parent_comment_id", JsonNull) else put("parent_comment_id", parentCommentId)
                    put("body", body)
                }
            ) { select() }
            .decodeList<JsonObject>()
            .firstOrNull() ?: error("Insert returned no row")
        val profiles = profilesFor(setOf(me))
        val author = profiles[me]
        SupabasePostComment(
            id = row.string("id"),
            postId = row.stringOrNull("post_id") ?: postId,
            authorId = row.stringOrNull("author_id"),
            authorUsername = author?.first,
            authorDisplayName = author?.second,
            parentCommentId = row.stringOrNull("parent_comment_id"),
            body = row.stringOrNull("body") ?: body,
            createdAt = row.epoch("created_at")
        )
    }

    suspend fun softDeleteComment(commentId: String) = dbCall {
        supabaseClient.postgrest["post_comments"].update(
            buildJsonObject { put("deleted_at", Instant.now().toString()) }
        ) {
            filter { eq("id", commentId) }
        }
        Unit
    }

    suspend fun moderateDeleteComment(commentId: String) = dbCall {
        supabaseClient.postgrest.rpc(
            function = "moderate_delete_comment",
            parameters = buildJsonObject { put("p_comment", commentId) }
        )
        Unit
    }

    suspend fun getStarters(communityId: String): List<SupabaseDiscussionStarter> = dbCall {
        supabaseClient.postgrest["community_discussion_starters"]
            .select {
                filter { eq("community_id", communityId) }
                order("sort_order", Order.ASCENDING)
                order("created_at", Order.ASCENDING)
                limit(20)
            }
            .decodeList<JsonObject>()
            .map { row ->
                SupabaseDiscussionStarter(
                    id = row.string("id"),
                    communityId = row.stringOrNull("community_id") ?: communityId,
                    prompt = row.stringOrNull("prompt") ?: "",
                    createdBy = row.stringOrNull("created_by"),
                    sortOrder = row["sort_order"]?.jsonPrimitive?.content?.toIntOrNull() ?: 0
                )
            }
    }

    suspend fun addStarter(communityId: String, prompt: String): SupabaseDiscussionStarter = dbCall {
        val id = UUID.randomUUID().toString()
        val me = currentUserId()
        val row = supabaseClient.postgrest["community_discussion_starters"]
            .insert(
                buildJsonObject {
                    put("id", id)
                    put("community_id", communityId)
                    put("prompt", prompt)
                    put("created_by", me)
                }
            ) { select() }
            .decodeList<JsonObject>()
            .firstOrNull() ?: error("Insert returned no row")
        SupabaseDiscussionStarter(
            id = row.string("id"),
            communityId = row.stringOrNull("community_id") ?: communityId,
            prompt = row.stringOrNull("prompt") ?: prompt,
            createdBy = row.stringOrNull("created_by"),
            sortOrder = row["sort_order"]?.jsonPrimitive?.content?.toIntOrNull() ?: 0
        )
    }

    suspend fun getMembers(communityId: String): List<SupabaseCommunityMemberRow> = dbCall {
        supabaseClient.postgrest.rpc(
            function = "get_community_members",
            parameters = buildJsonObject { put("p_community", communityId) }
        ).decodeList<JsonObject>().map { row ->
            SupabaseCommunityMemberRow(
                userId = row.stringOrNull("user_id") ?: "",
                username = row.stringOrNull("username") ?: "",
                displayName = row.stringOrNull("display_name") ?: "",
                avatarUrl = row.stringOrNull("avatar_url"),
                role = row.stringOrNull("role") ?: "MEMBER",
                status = row.stringOrNull("status") ?: "ACTIVE",
                joinedAt = row.epoch("joined_at")
            )
        }
    }

    suspend fun removeMember(communityId: String, userId: String) = dbCall {
        supabaseClient.postgrest.rpc(
            function = "remove_community_member",
            parameters = buildJsonObject {
                put("p_community", communityId)
                put("p_user", userId)
            }
        )
        Unit
    }

    suspend fun setMemberStatus(communityId: String, userId: String, status: String) = dbCall {
        supabaseClient.postgrest.rpc(
            function = "set_community_member_status",
            parameters = buildJsonObject {
                put("p_community", communityId)
                put("p_user", userId)
                put("p_status", status)
            }
        )
        Unit
    }

    private fun JsonObject.toPost(profiles: Map<String, Pair<String?, String?>>, fallbackCommunity: String): SupabasePost {
        val author = stringOrNull("author_id")?.let { profiles[it] }
        return SupabasePost(
            id = string("id"),
            communityId = stringOrNull("community_id") ?: fallbackCommunity,
            authorId = stringOrNull("author_id"),
            authorUsername = author?.first,
            authorDisplayName = author?.second,
            title = stringOrNull("title") ?: "",
            body = stringOrNull("body") ?: "",
            postType = stringOrNull("post_type") ?: "DISCUSSION",
            isPinned = this["is_pinned"]?.jsonPrimitive?.content?.toBooleanStrictOrNull() ?: false,
            createdAtIso = stringOrNull("created_at") ?: "",
            createdAt = epoch("created_at"),
            updatedAt = epoch("updated_at")
        )
    }

    private suspend fun profilesFor(ids: Set<String>): Map<String, Pair<String?, String?>> {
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
                    id to Pair(row.stringOrNull("username"), row.stringOrNull("display_name"))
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
