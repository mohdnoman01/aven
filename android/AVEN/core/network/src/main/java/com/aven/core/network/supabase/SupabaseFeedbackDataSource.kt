package com.aven.core.network.supabase

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.exceptions.HttpRequestException
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.gotrue.auth
import io.github.jan.supabase.postgrest.postgrest
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class SupabaseFeedbackDataSource @Inject constructor(
    private val supabaseClient: SupabaseClient
) {
    suspend fun submitFeedback(
        message: String,
        appVersion: String,
        androidVersion: String,
        device: String
    ) = dbCall {
        val user = supabaseClient.auth.currentUserOrNull()
            ?: throw SupabaseAuthException(null, "No authenticated user.")
        supabaseClient.postgrest["app_feedback"].insert(
            buildJsonObject {
                put("user_id", user.id)
                put("email", user.email)
                put("message", message)
                put("app_version", appVersion)
                put("android_version", androidVersion)
                put("device", device)
            }
        )
        Unit
    }

    private suspend fun <T> dbCall(block: suspend () -> T): T = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: RestException) {
        throw SupabaseAuthException(
            serverMessage = e.error,
            message = e.description ?: e.message ?: "Database request failed",
            cause = e
        )
    } catch (e: HttpRequestException) {
        throw SupabaseNetworkException("Could not reach the server.", e)
    } catch (e: IOException) {
        throw SupabaseNetworkException("Could not reach the server.", e)
    }
}
