package com.aven.core.network.di

import com.aven.core.network.BuildConfig
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.gotrue.Auth
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.realtime.Realtime
import io.github.jan.supabase.storage.Storage
import io.ktor.client.engine.okhttp.OkHttp
import javax.inject.Singleton
import kotlin.time.Duration.Companion.seconds

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    private const val DEFAULT_SUPABASE_URL = "https://your-project-id.supabase.co"
    private const val DEFAULT_SUPABASE_ANON_KEY = "your-anon-key"

    @Provides
    @Singleton
    fun provideSupabaseClient(): SupabaseClient {
        val url = BuildConfig.SUPABASE_URL.ifBlank { DEFAULT_SUPABASE_URL }
        val anonKey = BuildConfig.SUPABASE_ANON_KEY.ifBlank { DEFAULT_SUPABASE_ANON_KEY }

        return createSupabaseClient(
            supabaseUrl = url,
            supabaseKey = anonKey,
        ) {
            // OkHttp engine: CIO failed TLS-stage requests on real-device
            // carrier networks (repeated "Could not reach the server").
            httpEngine = OkHttp.create()
            install(Auth) {
                autoLoadFromStorage = true
                alwaysAutoRefresh = true
            }
            install(Postgrest)
            install(Realtime)
            install(Storage)
            // Bounded requests (TODO 1): explicit ceiling instead of the
            // library default, sized generously because storage uploads
            // share this client. Idempotent reads retry transient failures
            // (see NetworkRetry); writes stay single-attempt.
            requestTimeout = 60.seconds
        }
    }
}
