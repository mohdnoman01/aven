package com.aven.core.data.repository

import com.aven.core.common.result.Resource
import com.aven.core.data.error.toAppError
import com.aven.core.data.mapper.toDomain
import com.aven.core.domain.repository.MessageRepository
import com.aven.core.model.Message
import com.aven.core.network.supabase.SupabaseRoomDataSource
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart

class MessageRepositoryImpl @Inject constructor(
    private val dataSource: SupabaseRoomDataSource
) : MessageRepository {
    override fun getMessages(roomId: String): Flow<Resource<List<Message>>> =
        dataSource.observeMessages(roomId)
            .map { messages ->
                val success: Resource<List<Message>> = Resource.Success(messages.map { it.toDomain() })
                success
            }
            .onStart { emit(Resource.Loading) }
            .catch { emit(Resource.Error(it.toAppError())) }

    override suspend fun sendMessage(roomId: String, content: String): Resource<Message> = call {
        dataSource.sendMessage(roomId, content).toDomain()
    }

    private suspend fun <T> call(block: suspend () -> T): Resource<T> = try {
        Resource.Success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Resource.Error(e.toAppError())
    }
}
