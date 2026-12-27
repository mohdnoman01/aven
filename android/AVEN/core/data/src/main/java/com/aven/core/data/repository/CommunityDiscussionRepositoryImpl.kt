package com.aven.core.data.repository

import com.aven.core.common.result.Resource
import com.aven.core.data.error.toAppError
import com.aven.core.domain.repository.CommunityDiscussionRepository
import com.aven.core.model.Community
import com.aven.core.model.CommunityMemberInfo
import com.aven.core.model.CommunityPost
import com.aven.core.model.DiscussionStarter
import com.aven.core.model.PostComment
import com.aven.core.model.PostType
import com.aven.core.network.supabase.SupabaseCommunityDiscussionDataSource
import com.aven.core.network.supabase.SupabasePost
import com.aven.core.network.supabase.SupabasePostComment
import javax.inject.Inject
import kotlinx.coroutines.CancellationException

class CommunityDiscussionRepositoryImpl @Inject constructor(
    private val dataSource: SupabaseCommunityDiscussionDataSource
) : CommunityDiscussionRepository {

    override suspend fun getJoinedCommunities(): Resource<List<Community>> = guard {
        Resource.Success(dataSource.getJoinedCommunities().map { row ->
            Community(
                id = row.id,
                name = row.name,
                description = row.description.orEmpty()
            )
        })
    }

    override suspend fun getPosts(
        communityId: String,
        beforeIso: String?,
        limit: Int
    ): Resource<List<CommunityPost>> = guard {
        Resource.Success(dataSource.getPosts(communityId, beforeIso, limit).map { it.toDomain() })
    }

    override suspend fun createPost(
        communityId: String,
        title: String,
        body: String,
        postType: PostType
    ): Resource<CommunityPost> = guard {
        Resource.Success(dataSource.createPost(communityId, title.trim(), body, postType.name).toDomain())
    }

    override suspend fun editPost(
        postId: String,
        title: String,
        body: String,
        postType: PostType
    ): Resource<CommunityPost> = guard {
        Resource.Success(dataSource.editPost(postId, title.trim(), body, postType.name).toDomain())
    }

    override suspend fun deletePost(postId: String): Resource<Unit> = guard {
        dataSource.softDeletePost(postId)
        Resource.Success(Unit)
    }

    override suspend fun setPostPinned(postId: String, pinned: Boolean): Resource<Unit> = guard {
        dataSource.setPostPinned(postId, pinned)
        Resource.Success(Unit)
    }

    override suspend fun moderateDeletePost(postId: String): Resource<Unit> = guard {
        dataSource.moderateDeletePost(postId)
        Resource.Success(Unit)
    }

    override suspend fun getComments(postId: String, limit: Int): Resource<List<PostComment>> = guard {
        Resource.Success(dataSource.getComments(postId, limit).map { it.toDomain() })
    }

    override suspend fun addComment(
        postId: String,
        body: String,
        parentCommentId: String?
    ): Resource<PostComment> = guard {
        Resource.Success(dataSource.addComment(postId, body.trim(), parentCommentId).toDomain())
    }

    override suspend fun deleteComment(commentId: String): Resource<Unit> = guard {
        dataSource.softDeleteComment(commentId)
        Resource.Success(Unit)
    }

    override suspend fun moderateDeleteComment(commentId: String): Resource<Unit> = guard {
        dataSource.moderateDeleteComment(commentId)
        Resource.Success(Unit)
    }

    override suspend fun getStarters(communityId: String): Resource<List<DiscussionStarter>> = guard {
        Resource.Success(dataSource.getStarters(communityId).map { row ->
            DiscussionStarter(
                id = row.id,
                communityId = row.communityId,
                prompt = row.prompt,
                createdBy = row.createdBy,
                sortOrder = row.sortOrder
            )
        })
    }

    override suspend fun addStarter(communityId: String, prompt: String): Resource<DiscussionStarter> = guard {
        val row = dataSource.addStarter(communityId, prompt.trim())
        Resource.Success(
            DiscussionStarter(
                id = row.id,
                communityId = row.communityId,
                prompt = row.prompt,
                createdBy = row.createdBy,
                sortOrder = row.sortOrder
            )
        )
    }

    override suspend fun getMembers(communityId: String): Resource<List<CommunityMemberInfo>> = guard {
        Resource.Success(dataSource.getMembers(communityId).map { row ->
            CommunityMemberInfo(
                userId = row.userId,
                username = row.username,
                displayName = row.displayName,
                avatarUrl = row.avatarUrl,
                role = row.role,
                status = row.status,
                joinedAt = row.joinedAt
            )
        })
    }

    override suspend fun removeMember(communityId: String, userId: String): Resource<Unit> = guard {
        dataSource.removeMember(communityId, userId)
        Resource.Success(Unit)
    }

    override suspend fun setMemberStatus(communityId: String, userId: String, status: String): Resource<Unit> = guard {
        dataSource.setMemberStatus(communityId, userId, status)
        Resource.Success(Unit)
    }

    private fun SupabasePost.toDomain(): CommunityPost = CommunityPost(
        id = id,
        communityId = communityId,
        authorId = authorId,
        authorUsername = authorUsername,
        authorDisplayName = authorDisplayName,
        title = title,
        body = body,
        postType = runCatching { PostType.valueOf(postType.uppercase()) }.getOrDefault(PostType.DISCUSSION),
        isPinned = isPinned,
        createdAt = createdAt,
        updatedAt = updatedAt
    )

    private fun SupabasePostComment.toDomain(): PostComment = PostComment(
        id = id,
        postId = postId,
        authorId = authorId,
        authorUsername = authorUsername,
        authorDisplayName = authorDisplayName,
        parentCommentId = parentCommentId,
        body = body,
        createdAt = createdAt
    )

    private suspend fun <T> guard(block: suspend () -> Resource<T>): Resource<T> = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Resource.Error(e.toAppError())
    }
}
