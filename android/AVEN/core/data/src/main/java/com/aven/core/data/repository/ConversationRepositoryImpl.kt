package com.aven.core.data.repository

import com.aven.core.common.result.Resource
import com.aven.core.data.error.toAppError
import com.aven.core.domain.repository.ConversationRepository
import com.aven.core.model.Conversation
import com.aven.core.network.supabase.SupabaseConversationDataSource
import javax.inject.Inject
import kotlinx.coroutines.CancellationException

class ConversationRepositoryImpl @Inject constructor(
    private val dataSource: SupabaseConversationDataSource
) : ConversationRepository {

    override suspend fun getConversations(kind: String?, limit: Int): Resource<List<Conversation>> = try {
        Resource.Success(dataSource.getConversations(kind, limit).map { row ->
            Conversation(
                roomId = row.roomId,
                kind = row.kind,
                name = row.name,
                avatarPath = row.avatarPath,
                peerId = row.peerId,
                peerUsername = row.peerUsername,
                peerDisplayName = row.peerDisplayName,
                peerAvatarUrl = row.peerAvatarUrl,
                lastMessagePreview = row.lastMessagePreview,
                lastMessageAt = row.lastMessageAt,
                unreadCount = row.unreadCount,
                muted = row.muted,
                notifyLevel = row.notifyLevel
            )
        })
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Resource.Error(e.toAppError())
    }
}
