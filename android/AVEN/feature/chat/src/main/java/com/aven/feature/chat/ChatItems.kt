package com.aven.feature.chat

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class ChatMemberInfo(
    val userId: String,
    val displayName: String,
    val avatarUrl: String? = null
)

sealed interface ChatItem {
    val key: String

    data class TimeSeparator(val label: String) : ChatItem {
        override val key: String = "sep-$label"
    }

    data object NewMessagesDivider : ChatItem {
        override val key: String = "new-messages-divider"
    }

    data class SystemLine(val text: String) : ChatItem {
        override val key: String = "sys-$text-hash"
    }

    data class MessageItem(
        val message: ChatMessage,
        val isFirstInRun: Boolean,
        val isLastInRun: Boolean,
        val showName: Boolean,
        val showAvatar: Boolean
    ) : ChatItem {
        override val key: String = "msg-${message.id}"
    }
}

private const val RUN_GAP_MS = 5 * 60 * 1000L
private const val SEPARATOR_GAP_MS = 60 * 60 * 1000L

/**
 * Pure presentation builder for the chat thread (Instagram-style layout):
 * - runs of consecutive messages from the same sender (max gap 5 min),
 *   separated by sender change, system lines, or time separators
 * - sender name above the first message of a run (rooms only)
 * - avatar only on the last message of a run (others' messages)
 * - time separator when the gap exceeds 1 hour or the day changes
 * - one "New messages" divider before the first unread message
 */
fun buildChatItems(
    messagesNewestFirst: List<ChatMessage>,
    members: Map<String, ChatMemberInfo>,
    myId: String?,
    isDirect: Boolean,
    lastReadAtOpen: Long?,
    zone: ZoneId = ZoneId.systemDefault()
): List<ChatItem> {
    if (messagesNewestFirst.isEmpty()) return emptyList()

    val ascending = messagesNewestFirst.sortedBy { it.timestamp }
    val showNames = !isDirect
    val items = mutableListOf<ChatItem>()
    var dividerPlaced = false
    var prev: ChatMessage? = null

    fun isNewSeparator(prevMsg: ChatMessage?, cur: ChatMessage): Boolean {
        if (prevMsg == null) return false
        if (cur.timestamp - prevMsg.timestamp > SEPARATOR_GAP_MS) return true
        val prevDate = Instant.ofEpochMilli(prevMsg.timestamp).atZone(zone).toLocalDate()
        val curDate = Instant.ofEpochMilli(cur.timestamp).atZone(zone).toLocalDate()
        return curDate != prevDate
    }

    fun breaksRun(prevMsg: ChatMessage?, cur: ChatMessage): Boolean {
        if (prevMsg == null) return true
        if (cur.senderId.isBlank() || prevMsg.senderId != cur.senderId) return true
        if (cur.timestamp - prevMsg.timestamp > RUN_GAP_MS) return true
        if (isNewSeparator(prevMsg, cur)) return true
        return false
    }

    ascending.forEachIndexed { index, message ->
        val previous = ascending.getOrNull(index - 1)
        val next = ascending.getOrNull(index + 1)

        val needsSeparator = isNewSeparator(previous, message)
        if (needsSeparator && previous != null) {
            items += ChatItem.TimeSeparator(formatSeparator(message.timestamp, zone))
        }

        if (!dividerPlaced && lastReadAtOpen != null && myId != null &&
            message.senderId != myId && message.timestamp > lastReadAtOpen
        ) {
            items += ChatItem.NewMessagesDivider
            dividerPlaced = true
        }

        if (message.type == com.aven.core.model.MessageType.SYSTEM) {
            items += ChatItem.SystemLine(message.text.orEmpty())
            return@forEachIndexed
        }

        val firstInRun = breaksRun(previous, message)
        val lastInRun = next == null || breaksRun(message, next) ||
            next.type == com.aven.core.model.MessageType.SYSTEM

        items += ChatItem.MessageItem(
            message = message,
            isFirstInRun = firstInRun,
            isLastInRun = lastInRun,
            showName = showNames && !message.isMine && firstInRun,
            showAvatar = !message.isMine && lastInRun
        )
    }

    return items
}

private fun formatSeparator(timestamp: Long, zone: ZoneId): String {
    val dateTime = Instant.ofEpochMilli(timestamp).atZone(zone)
    val time = DateTimeFormatter.ofPattern("h:mm a", Locale.US).format(dateTime)
    val today = Instant.now().atZone(zone).toLocalDate()
    val yesterday = today.minusDays(1)
    val date = dateTime.toLocalDate()
    return when (date) {
        today -> time
        yesterday -> "Yesterday $time"
        else -> DateTimeFormatter.ofPattern("MMM d, h:mm a", Locale.US).format(dateTime)
    }
}

fun senderNameFor(message: ChatMessage, members: Map<String, ChatMemberInfo>): String =
    members[message.senderId]?.displayName ?: message.senderName
