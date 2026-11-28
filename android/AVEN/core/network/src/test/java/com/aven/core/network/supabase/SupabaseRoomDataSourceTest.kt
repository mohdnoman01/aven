package com.aven.core.network.supabase

import org.junit.Assert.assertEquals
import org.junit.Test

class SupabaseRoomDataSourceTest {

    @Test
    fun `mergeMessages dedupes by id and keeps chronological order`() {
        val first = message("1", 100L)
        val second = message("2", 200L)

        val merged = mergeMessages(listOf(second), listOf(first, first.copy(body = "ignored")))

        assertEquals(listOf(first, second), merged)
    }

    private fun message(id: String, createdAt: Long) = SupabaseMessage(
        id = id,
        roomId = "room",
        senderId = "sender",
        senderName = "sender",
        senderAvatarUrl = null,
        body = "body",
        createdAt = createdAt
    )
}
