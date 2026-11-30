package com.aven.core.domain.repository

import com.aven.core.common.result.Resource
import com.aven.core.model.ProfileSuggestion

interface ProfileSuggestionRepository {
    suspend fun getSuggestions(limit: Int = 8): Resource<List<ProfileSuggestion>>
}
