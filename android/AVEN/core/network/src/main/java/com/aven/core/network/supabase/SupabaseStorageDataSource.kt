package com.aven.core.network.supabase

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.storage.storage
import javax.inject.Inject
import kotlin.time.Duration.Companion.minutes

class SupabaseStorageDataSource @Inject constructor(
    private val supabaseClient: SupabaseClient
) {
    suspend fun uploadMessageMedia(path: String, bytes: ByteArray, contentType: String): String {
        val bucket = supabaseClient.storage.from("message-media")
        bucket.upload(path, bytes, upsert = false)
        return signedUrl(path)
    }

    suspend fun signedUrl(path: String): String =
        runCatching { supabaseClient.storage.from("message-media").createSignedUrl(path, 30.minutes) }
            .getOrElse { path }
}
