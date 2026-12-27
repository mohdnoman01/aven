package com.aven.core.domain.repository

import com.aven.core.common.result.Resource
import com.aven.core.model.Community
import com.aven.core.model.CommunityMemberInfo
import com.aven.core.model.CommunityPost
import com.aven.core.model.DiscussionStarter
import com.aven.core.model.PostComment
import com.aven.core.model.PostType

interface CommunityDiscussionRepository {
    /** Communities the signed-in user actively belongs to (discussions entry list). */
    suspend fun getJoinedCommunities(): Resource<List<Community>>

    /** Pinned-first, then latest. [beforeIso] is a created_at cursor for paging. */
    suspend fun getPosts(communityId: String, beforeIso: String? = null, limit: Int = 30): Resource<List<CommunityPost>>

    suspend fun createPost(
        communityId: String,
        title: String,
        body: String,
        postType: PostType = PostType.DISCUSSION
    ): Resource<CommunityPost>

    suspend fun editPost(postId: String, title: String, body: String, postType: PostType): Resource<CommunityPost>

    /** Author soft-delete (own posts only; enforced by RLS + column grants). */
    suspend fun deletePost(postId: String): Resource<Unit>

    suspend fun setPostPinned(postId: String, pinned: Boolean): Resource<Unit>

    suspend fun moderateDeletePost(postId: String): Resource<Unit>

    suspend fun getComments(postId: String, limit: Int = 100): Resource<List<PostComment>>

    suspend fun addComment(postId: String, body: String, parentCommentId: String? = null): Resource<PostComment>

    suspend fun deleteComment(commentId: String): Resource<Unit>

    suspend fun moderateDeleteComment(commentId: String): Resource<Unit>

    suspend fun getStarters(communityId: String): Resource<List<DiscussionStarter>>

    suspend fun addStarter(communityId: String, prompt: String): Resource<DiscussionStarter>

    suspend fun getMembers(communityId: String): Resource<List<CommunityMemberInfo>>

    suspend fun removeMember(communityId: String, userId: String): Resource<Unit>

    suspend fun setMemberStatus(communityId: String, userId: String, status: String): Resource<Unit>
}
