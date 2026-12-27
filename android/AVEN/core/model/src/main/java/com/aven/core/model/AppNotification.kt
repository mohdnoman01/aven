package com.aven.core.model

data class AppNotification(
    val id: String,
    val recipientId: String,
    val actorId: String? = null,
    val notificationType: String,
    val entityType: String? = null,
    val entityId: String? = null,
    val roomId: String? = null,
    val roomName: String? = null,
    val communityId: String? = null,
    val isRead: Boolean = false,
    val createdAt: Long = 0L,
    val actorUsername: String? = null,
    val actorDisplayName: String? = null,
    val actorAvatarUrl: String? = null
) {
    val actorLabel: String
        get() = actorDisplayName?.takeIf { it.isNotBlank() }
            ?: actorUsername?.takeIf { it.isNotBlank() }
            ?: "Someone"

    val subtitle: String
        get() = when (notificationType) {
            "FRIEND_REQUEST" -> "sent you a friend request"
            "FRIEND_ACCEPTED" -> "accepted your friend request"
            "MESSAGE" -> "sent you a message in ${roomName?.takeIf { it.isNotBlank() } ?: "a chat"}"
            "POST_COMMENT" -> "commented on a post"
            "COMMENT_REPLY" -> "replied to your comment"
            "ANNOUNCEMENT" -> "posted an announcement"
            "ROOM_INVITE" -> "invited you to a room"
            "MENTION" -> "mentioned you"
            else -> "has an update for you"
        }
}

data class NotificationPreferences(
    /** UTC minutes-of-day (0..1439), null = quiet hours off. */
    val quietStartMinUtc: Int? = null,
    val quietEndMinUtc: Int? = null,
    val digestEnabled: Boolean = true
) {
    val quietEnabled: Boolean get() = quietStartMinUtc != null && quietEndMinUtc != null
}
