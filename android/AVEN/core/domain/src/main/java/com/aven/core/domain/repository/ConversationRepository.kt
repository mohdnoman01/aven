package com.aven.core.domain.repository

import com.aven.core.common.result.Resource
import com.aven.core.model.Conversation

interface ConversationRepository {
    suspend fun getConversations(kind: String? = null, limit: Int = 50): Resource<List<Conversation>>
}
