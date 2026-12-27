package com.aven.core.data.repository

import com.aven.core.common.result.Resource
import com.aven.core.data.error.toAppError
import com.aven.core.domain.repository.NotificationRepository
import com.aven.core.model.AppNotification
import com.aven.core.model.NotificationPreferences
import com.aven.core.network.supabase.SupabaseNotificationDataSource
import com.aven.core.network.supabase.SupabaseNotificationPreferencesRow
import javax.inject.Inject
import kotlinx.coroutines.CancellationException

class NotificationRepositoryImpl @Inject constructor(
    private val dataSource: SupabaseNotificationDataSource
) : NotificationRepository {

    override suspend fun getNotifications(limit: Int, beforeIso: String?): Resource<List<AppNotification>> = guard {
        Resource.Success(dataSource.getNotifications(limit, beforeIso).map { row ->
            AppNotification(
                id = row.id,
                recipientId = row.recipientId,
                actorId = row.actorId,
                notificationType = row.notificationType,
                entityType = row.entityType,
                entityId = row.entityId,
                roomId = row.roomId,
                roomName = row.roomName,
                communityId = row.communityId,
                isRead = row.isRead,
                createdAt = row.createdAt,
                actorUsername = row.actorUsername,
                actorDisplayName = row.actorDisplayName,
                actorAvatarUrl = row.actorAvatarUrl
            )
        })
    }

    override suspend fun markRead(notificationId: String): Resource<Unit> = guard {
        dataSource.markRead(notificationId)
        Resource.Success(Unit)
    }

    override suspend fun markAllRead(): Resource<Unit> = guard {
        dataSource.markAllRead()
        Resource.Success(Unit)
    }

    override suspend fun getPreferences(): Resource<NotificationPreferences> = guard {
        val row = dataSource.getPreferences()
        Resource.Success(
            NotificationPreferences(
                quietStartMinUtc = row.quietStartMinUtc,
                quietEndMinUtc = row.quietEndMinUtc,
                digestEnabled = row.digestEnabled
            )
        )
    }

    override suspend fun savePreferences(preferences: NotificationPreferences): Resource<Unit> = guard {
        dataSource.savePreferences(
            SupabaseNotificationPreferencesRow(
                quietStartMinUtc = preferences.quietStartMinUtc,
                quietEndMinUtc = preferences.quietEndMinUtc,
                digestEnabled = preferences.digestEnabled
            )
        )
        Resource.Success(Unit)
    }

    private suspend fun <T> guard(block: suspend () -> Resource<T>): Resource<T> = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Resource.Error(e.toAppError())
    }
}
