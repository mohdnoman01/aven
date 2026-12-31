package com.aven.core.model

/**
 * A 24-hour photo story. Backed by the existing `stories` table
 * (20261211010200) — no duplicate schema. [mediaUrl] is a short-lived
 * signed URL resolved at read time, never persisted.
 */
data class Story(
    val id: String,
    val authorId: String,
    val authorUsername: String? = null,
    val authorDisplayName: String? = null,
    val authorAvatarUrl: String? = null,
    val mediaPath: String,
    val mediaUrl: String? = null,
    val createdAt: Long = 0L,
    val expiresAt: Long = 0L,
    val isMine: Boolean = false,
    val isViewed: Boolean = false
) {
    val authorLabel: String
        get() = authorDisplayName?.takeIf { it.isNotBlank() }
            ?: authorUsername?.takeIf { it.isNotBlank() }
            ?: "Someone"
}
