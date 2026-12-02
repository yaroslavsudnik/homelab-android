package com.homelab.core.network.di

import com.homelab.core.model.ChatLimits
import com.homelab.core.network.NetworkClientFactory
import com.homelab.core.network.NetworkTimeoutConfig
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient

/**
 * SSE profile for chat streaming: a third `OkHttpClient` with long read timeout.
 * No Retrofit is needed because the stream is driven by `okhttp-sse` directly.
 */
@Module
@InstallIn(SingletonComponent::class)
object SseModule {

    @Provides
    @Singleton
    @Sse
    fun provideSseTimeoutConfig(): NetworkTimeoutConfig = NetworkTimeoutConfig(
        connectMs = ChatLimits.SSE_CONNECT_TIMEOUT_MS,
        readMs = ChatLimits.SSE_READ_TIMEOUT_MS,
        writeMs = ChatLimits.SSE_WRITE_TIMEOUT_MS,
    )

    @Provides
    @Singleton
    @Sse
    fun provideSseOkHttpClient(
        json: Json,
        @DebugLogging debugLogging: Boolean,
        @Sse timeouts: NetworkTimeoutConfig,
    ): OkHttpClient = NetworkClientFactory(
        json = json,
        debugLogging = debugLogging,
        timeouts = timeouts,
    ).okHttpClient()
}
