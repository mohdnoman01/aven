package com.aven.core.model

enum class PostType { DISCUSSION, QUESTION, RESOURCE, ANNOUNCEMENT }

data class CommunityPost(
    val id: String,
    val communityId: String,
    val authorId: String? = null,
    val authorUsername: String? = null,
    val authorDisplayName: String? = null,
    val title: String,
    val body: String = "",
    val postType: PostType = PostType.DISCUSSION,
    val isPinned: Boolean = false,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val commentCount: Int = 0
)

data class PostComment(
    val id: String,
    val postId: String,
    val authorId: String? = null,
    val authorUsername: String? = null,
    val authorDisplayName: String? = null,
    val parentCommentId: String? = null,
    val body: String,
    val createdAt: Long = 0L
) {
    val authorLabel: String
        get() = authorDisplayName?.takeIf { it.isNotBlank() }
            ?: authorUsername?.takeIf { it.isNotBlank() }
            ?: "Deleted user"
}

data class DiscussionStarter(
    val id: String,
    val communityId: String,
    val prompt: String,
    val createdBy: String? = null,
    val sortOrder: Int = 0
)

data class CommunityMemberInfo(
    val userId: String,
    val username: String = "",
    val displayName: String = "",
    val avatarUrl: String? = null,
    val role: String = "MEMBER",
    val status: String = "ACTIVE",
    val joinedAt: Long = 0L
) {
    val label: String get() = displayName.ifBlank { username.ifBlank { "Member" } }
    val isModerator: Boolean get() = role == "OWNER" || role == "MODERATOR"
}
