package com.aven.core.network.supabase

import com.aven.core.network.BuildConfig
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.exceptions.HttpRequestException
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.gotrue.auth
import io.github.jan.supabase.storage.storage
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlin.time.Duration.Companion.minutes

class SupabaseStorageDataSource @Inject constructor(
    private val supabaseClient: SupabaseClient
) {
    suspend fun uploadMessageMedia(path: String, bytes: ByteArray, contentType: String): String = storageCall {
        val bucket = supabaseClient.storage.from("message-media")
        bucket.upload(path, bytes, upsert = false)
        signedUrl(path)
    }

    suspend fun uploadAvatar(bytes: ByteArray): String = storageCall {
        val userId = supabaseClient.auth.currentUserOrNull()?.id
            ?: throw SupabaseAuthException(null, "No authenticated user.")
        val path = "$userId/avatar.jpg"
        supabaseClient.storage.from("avatars").upload(path, bytes, upsert = true)
        val base = BuildConfig.SUPABASE_URL.trimEnd('/')
        "$base/storage/v1/object/public/avatars/$path"
    }

    // Storage RestException messages include request headers (incl. bearer token) - never surface them raw.
    private suspend fun <T> storageCall(block: suspend () -> T): T = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: RestException) {
        throw SupabaseAuthException(serverMessage = null, message = "Storage request failed", cause = e)
    } catch (e: HttpRequestException) {
        throw SupabaseNetworkException("Could not reach the server.", e)
    } catch (e: IOException) {
        throw SupabaseNetworkException("Could not reach the server.", e)
    }

    suspend fun signedUrl(path: String): String =
        runCatching { supabaseClient.storage.from("message-media").createSignedUrl(path, 30.minutes) }
            .getOrElse { path }
}
