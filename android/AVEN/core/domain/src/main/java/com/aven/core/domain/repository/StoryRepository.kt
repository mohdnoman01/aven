package com.aven.core.domain.repository

import com.aven.core.common.result.Resource
import com.aven.core.model.Story

/** Active (unexpired) stories visible to the caller, own story first. */
interface StoryRepository {

    suspend fun getActiveStories(): Resource<List<Story>>

    /** Upload a compressed JPEG and publish it as a 24h story. */
    suspend fun createStory(jpegBytes: ByteArray): Resource<Story>

    suspend fun deleteStory(storyId: String): Resource<Unit>

    suspend fun markViewed(storyId: String): Resource<Unit>
}
