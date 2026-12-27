package com.aven.core.domain.repository

import com.aven.core.common.result.Resource
import com.aven.core.model.AppNotification
import com.aven.core.model.NotificationPreferences

interface NotificationRepository {
    suspend fun getNotifications(limit: Int = 50, beforeIso: String? = null): Resource<List<AppNotification>>
    suspend fun markRead(notificationId: String): Resource<Unit>
    suspend fun markAllRead(): Resource<Unit>
    suspend fun getPreferences(): Resource<NotificationPreferences>
    suspend fun savePreferences(preferences: NotificationPreferences): Resource<Unit>
}
