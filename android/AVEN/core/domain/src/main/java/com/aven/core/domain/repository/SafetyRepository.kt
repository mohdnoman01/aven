package com.aven.core.domain.repository

import com.aven.core.common.result.Resource
import com.aven.core.model.BlockedUser
import com.aven.core.model.ReportReason
import com.aven.core.model.ReportTargetType

interface SafetyRepository {
    suspend fun blockUser(userId: String): Resource<Unit>
    suspend fun unblockUser(userId: String): Resource<Unit>
    suspend fun getBlockedUsers(): Resource<List<BlockedUser>>
    suspend fun reportContent(
        targetType: ReportTargetType,
        targetId: String,
        reason: ReportReason,
        details: String? = null
    ): Resource<Unit>
    suspend fun isBlockedBetween(a: String, b: String): Resource<Boolean>
}
