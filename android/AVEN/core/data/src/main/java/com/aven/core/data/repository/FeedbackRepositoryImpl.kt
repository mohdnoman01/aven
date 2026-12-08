package com.aven.core.data.repository

import com.aven.core.common.result.Resource
import com.aven.core.data.error.toAppError
import com.aven.core.domain.repository.FeedbackRepository
import com.aven.core.network.supabase.SupabaseFeedbackDataSource
import javax.inject.Inject
import kotlinx.coroutines.CancellationException

class FeedbackRepositoryImpl @Inject constructor(
    private val dataSource: SupabaseFeedbackDataSource
) : FeedbackRepository {
    override suspend fun submitFeedback(
        message: String,
        appVersion: String,
        androidVersion: String,
        device: String
    ): Resource<Unit> = try {
        dataSource.submitFeedback(message, appVersion, androidVersion, device)
        Resource.Success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Resource.Error(e.toAppError())
    }
}
