package com.aven.core.data.repository

import com.aven.core.common.result.Resource
import com.aven.core.data.error.toAppError
import com.aven.core.data.mapper.toDomain
import com.aven.core.domain.repository.ProfileSuggestionRepository
import com.aven.core.model.ProfileSuggestion
import com.aven.core.network.supabase.SupabaseInterestDataSource
import javax.inject.Inject
import kotlinx.coroutines.CancellationException

class ProfileSuggestionRepositoryImpl @Inject constructor(
    private val dataSource: SupabaseInterestDataSource
) : ProfileSuggestionRepository {
    override suspend fun getSuggestions(limit: Int): Resource<List<ProfileSuggestion>> = call {
        dataSource.getProfileSuggestions(limit).map { it.toDomain() }
    }

    private suspend fun <T> call(block: suspend () -> T): Resource<T> = try {
        Resource.Success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Resource.Error(e.toAppError())
    }
}
