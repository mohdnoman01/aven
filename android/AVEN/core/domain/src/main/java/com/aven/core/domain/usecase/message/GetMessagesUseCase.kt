package com.aven.core.domain.usecase.message

import com.aven.core.common.result.Resource
import com.aven.core.domain.repository.MessageRepository
import com.aven.core.model.Message
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class GetMessagesUseCase @Inject constructor(private val repository: MessageRepository) {
    operator fun invoke(roomId: String): Flow<Resource<List<Message>>> {
        return repository.getMessages(roomId)
    }
}
