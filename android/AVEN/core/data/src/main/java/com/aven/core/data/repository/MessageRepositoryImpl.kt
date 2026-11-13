package com.aven.core.data.repository

import com.aven.core.common.result.Resource
import com.aven.core.domain.repository.MessageRepository
import com.aven.core.model.Message
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import javax.inject.Inject

class MessageRepositoryImpl @Inject constructor() : MessageRepository {
    override fun getMessages(roomId: String): Flow<Resource<List<Message>>> {
        val sample = listOf(
            Message("m1", roomId, "u1", "Alice", null, "Hello AVEN!"),
            Message("m2", roomId, "u2", "Bob", null, "Welcome to the community!")
        )
        return flowOf(Resource.Success(sample))
    }

    override suspend fun sendMessage(roomId: String, content: String): Resource<Message> {
        val msg = Message("m3", roomId, "u1", "You", null, content)
        return Resource.Success(msg)
    }
}
