package com.aven.core.data.repository

import com.aven.core.common.result.Resource
import com.aven.core.data.error.toAppError
import com.aven.core.domain.repository.ProfileRepository
import com.aven.core.model.User
import com.aven.core.network.supabase.SupabaseProfileDataSource
import javax.inject.Inject
import kotlinx.coroutines.CancellationException

class ProfileRepositoryImpl @Inject constructor(
    private val dataSource: SupabaseProfileDataSource
) : ProfileRepository {

    override suspend fun getProfile(): Resource<User> = call {
        val profile = dataSource.getCurrentProfile()
        User(
            id = profile.id,
            username = profile.username,
            email = profile.email.orEmpty(),
            bio = profile.bio
        )
    }

    override suspend fun updateUsername(username: String): Resource<Unit> = call {
        dataSource.updateUsername(username)
    }

    override suspend fun updateBio(bio: String): Resource<Unit> = call {
        dataSource.updateBio(bio)
    }

    private suspend fun <T> call(block: suspend () -> T): Resource<T> = try {
        Resource.Success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Resource.Error(e.toAppError())
    }
}
