package com.aven.core.domain.repository

import com.aven.core.common.result.Resource

interface FeedbackRepository {
    suspend fun submitFeedback(
        message: String,
        appVersion: String,
        androidVersion: String,
        device: String
    ): Resource<Unit>
}
