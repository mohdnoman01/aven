package com.aven.core.domain.usecase.message

import com.aven.core.common.result.Resource
import com.aven.core.domain.repository.MessageRepository
import javax.inject.Inject

class ConsumeMessageViewUseCase @Inject constructor(private val repository: MessageRepository) {
    suspend operator fun invoke(messageId: String): Resource<Boolean> = repository.consumeMessageView(messageId)
}
