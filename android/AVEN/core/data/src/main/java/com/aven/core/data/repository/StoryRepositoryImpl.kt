package com.aven.core.data.repository

import com.aven.core.common.result.Resource
import com.aven.core.data.error.toAppError
import com.aven.core.domain.repository.StoryRepository
import com.aven.core.model.Story
import com.aven.core.network.supabase.SupabaseStory
import com.aven.core.network.supabase.SupabaseStoryDataSource
import javax.inject.Inject
import kotlinx.coroutines.CancellationException

class StoryRepositoryImpl @Inject constructor(
    private val dataSource: SupabaseStoryDataSource
) : StoryRepository {

    override suspend fun getActiveStories(): Resource<List<Story>> = guard {
        Resource.Success(dataSource.getActiveStories().map { it.toDomain() })
    }

    override suspend fun createStory(jpegBytes: ByteArray): Resource<Story> = guard {
        Resource.Success(dataSource.createStory(jpegBytes).toDomain())
    }

    override suspend fun deleteStory(storyId: String): Resource<Unit> = guard {
        dataSource.deleteStory(storyId)
        Resource.Success(Unit)
    }

    override suspend fun markViewed(storyId: String): Resource<Unit> = guard {
        dataSource.markViewed(storyId)
        Resource.Success(Unit)
    }

    private suspend fun <T> guard(block: suspend () -> Resource<T>): Resource<T> = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Resource.Error(e.toAppError())
    }

    private fun SupabaseStory.toDomain() = Story(
        id = id,
        authorId = authorId,
        authorUsername = authorUsername,
        authorDisplayName = authorDisplayName,
        authorAvatarUrl = authorAvatarUrl,
        mediaPath = mediaPath,
        mediaUrl = mediaUrl,
        createdAt = createdAt,
        expiresAt = expiresAt,
        isMine = isMine,
        isViewed = isViewed
    )
}
