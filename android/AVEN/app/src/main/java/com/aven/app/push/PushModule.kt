package com.aven.app.push

import android.content.Context
import com.aven.core.network.BuildConfig as NetworkBuildConfig
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.ktor.client.engine.okhttp.OkHttp
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.gotrue.Auth
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.realtime.Realtime
import io.github.jan.supabase.storage.Storage
import javax.inject.Singleton
import kotlin.time.Duration.Companion.seconds

@Module
@InstallIn(SingletonComponent::class)
object PushModule {
    @Provides
    @Singleton
    fun providePushNotifier(
        @ApplicationContext context: Context
    ): PushNotifier {
        val client = createSupabaseClient(
            supabaseUrl = NetworkBuildConfig.SUPABASE_URL,
            supabaseKey = NetworkBuildConfig.SUPABASE_ANON_KEY
        ) {
            // Same OkHttp engine as the main client (CIO failed on device TLS).
            httpEngine = OkHttp.create()
            install(Auth)
            install(Postgrest)
            install(Realtime)
            install(Storage)
            // Same bounded request timeout as the main client (TODO 1).
            requestTimeout = 60.seconds
        }
        return PushNotifier(context, client)
    }
}
