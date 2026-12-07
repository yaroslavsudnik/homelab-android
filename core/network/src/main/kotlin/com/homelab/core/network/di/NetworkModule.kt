package com.homelab.core.network.di

import com.homelab.core.network.NetworkClientFactory
import com.homelab.core.network.NetworkTimeoutConfig
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import retrofit2.Retrofit

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        // Request bodies must carry defaulted fields (`stream`, `max_tokens`, `temperature`).
        encodeDefaults = true
    }

    @Provides
    @Singleton
    fun provideTimeoutConfig(): NetworkTimeoutConfig = NetworkTimeoutConfig.Default

    @Provides
    @Singleton
    @DebugLogging
    fun provideDebugLogging(): Boolean = com.homelab.core.network.BuildConfig.DEBUG

    @Provides
    @Singleton
    fun provideOkHttpClient(factory: NetworkClientFactory): OkHttpClient = factory.okHttpClient()

    @Provides
    @Singleton
    fun provideRetrofit(factory: NetworkClientFactory): Retrofit = factory.retrofit()
}
