package com.aven.core.network.supabase

import com.aven.core.network.BuildConfig
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.exceptions.HttpRequestException
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.gotrue.auth
import io.github.jan.supabase.storage.storage
import java.io.IOException
import java.util.UUID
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
        // Unique filename per upload: the public URL changes every time, so
        // image caches never serve a stale photo.
        val filename = "${UUID.randomUUID()}.jpg"
        val path = "$userId/$filename"
        val bucket = supabaseClient.storage.from("avatars")
        bucket.upload(path, bytes, upsert = false)
        // Best-effort cleanup of previous avatars; never fail the upload for it.
        runCatching {
            val stale = bucket.list(userId)
                .map { it.name }
                .filter { it != filename }
                .map { "$userId/$it" }
            if (stale.isNotEmpty()) bucket.delete(stale)
        }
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

    // Best-effort cleanup of the caller's own objects (used before account
    // deletion). Never throws for individual failures.
    suspend fun deleteOwnObjectsBestEffort() = storageCall {
        val userId = supabaseClient.auth.currentUserOrNull()?.id ?: return@storageCall
        listOf("avatars", "stories").forEach { bucketName ->
            runCatching {
                val bucket = supabaseClient.storage.from(bucketName)
                val names = bucket.list(userId).map { it.name }
                if (names.isNotEmpty()) {
                    bucket.delete(names.map { "$userId/$it" })
                }
            }
        }
    }

    suspend fun signedUrl(path: String): String =
        runCatching { supabaseClient.storage.from("message-media").createSignedUrl(path, 30.minutes) }
            .getOrElse { path }
}
