package com.aven.core.data.repository

import com.aven.core.common.result.Resource
import com.aven.core.data.error.toAppError
import com.aven.core.domain.repository.SafetyRepository
import com.aven.core.model.BlockedUser
import com.aven.core.model.ReportReason
import com.aven.core.model.ReportTargetType
import com.aven.core.network.supabase.SupabaseSafetyDataSource
import javax.inject.Inject
import kotlinx.coroutines.CancellationException

class SafetyRepositoryImpl @Inject constructor(
    private val dataSource: SupabaseSafetyDataSource
) : SafetyRepository {

    override suspend fun blockUser(userId: String): Resource<Unit> = call {
        dataSource.blockUser(userId)
    }

    override suspend fun unblockUser(userId: String): Resource<Unit> = call {
        dataSource.unblockUser(userId)
    }

    override suspend fun getBlockedUsers(): Resource<List<BlockedUser>> = call {
        dataSource.getBlockedUsers().map {
            BlockedUser(id = it.id, username = it.username, displayName = it.displayName, avatarUrl = it.avatarUrl)
        }
    }

    override suspend fun reportContent(
        targetType: ReportTargetType,
        targetId: String,
        reason: ReportReason,
        details: String?
    ): Resource<Unit> = call {
        dataSource.reportContent(targetType.name, targetId, reason.name, details)
    }

    override suspend fun isBlockedBetween(a: String, b: String): Resource<Boolean> = call {
        dataSource.isBlockedBetween(a, b)
    }

    private suspend fun <T> call(block: suspend () -> T): Resource<T> = try {
        Resource.Success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Resource.Error(e.toAppError())
    }
}
