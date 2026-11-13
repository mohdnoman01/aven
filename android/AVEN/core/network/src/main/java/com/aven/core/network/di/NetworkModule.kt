package com.aven.core.network.di

import com.aven.core.network.realtime.RealtimeManager
import com.aven.core.network.supabase.SupabaseAuthDataSource
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    fun provideSupabaseAuthDataSource(): SupabaseAuthDataSource {
        return SupabaseAuthDataSource()
    }

    @Provides
    @Singleton
    fun provideRealtimeManager(): RealtimeManager {
        return RealtimeManager()
    }
}
