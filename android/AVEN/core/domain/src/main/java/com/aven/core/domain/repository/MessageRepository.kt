package com.aven.core.domain.repository

import com.aven.core.common.result.Resource
import com.aven.core.model.Message
import kotlinx.coroutines.flow.Flow

interface MessageRepository {
    fun getMessages(roomId: String): Flow<Resource<List<Message>>>
    suspend fun sendMessage(roomId: String, content: String): Resource<Message>
}
