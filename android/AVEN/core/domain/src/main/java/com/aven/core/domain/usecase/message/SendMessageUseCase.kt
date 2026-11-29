package com.aven.core.domain.usecase.message

import com.aven.core.common.result.Resource
import com.aven.core.domain.repository.MessageRepository
import com.aven.core.model.Message
import javax.inject.Inject

class SendMessageUseCase @Inject constructor(private val repository: MessageRepository) {
    suspend operator fun invoke(roomId: String, content: String): Resource<Message> {
        return repository.sendMessage(roomId, content)
    }
}
