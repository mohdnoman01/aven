package com.aven.core.domain.usecase.message

import com.aven.core.common.result.Resource
import com.aven.core.domain.repository.MessageRepository
import com.aven.core.model.Message
import com.aven.core.model.ViewLimit
import javax.inject.Inject

class SendMediaMessageUseCase @Inject constructor(private val repository: MessageRepository) {
    suspend operator fun invoke(
        roomId: String,
        messageType: String,
        body: String = "",
        mediaPath: String? = null,
        mediaMime: String? = null,
        mediaSizeBytes: Long? = null,
        mediaDurationMs: Int? = null,
        viewLimit: ViewLimit = ViewLimit.UNLIMITED,
        payloadJson: String = "{}"
    ): Resource<Message> = repository.sendMediaMessage(
        roomId, messageType, body, mediaPath, mediaMime, mediaSizeBytes, mediaDurationMs, viewLimit, payloadJson
    )
}
