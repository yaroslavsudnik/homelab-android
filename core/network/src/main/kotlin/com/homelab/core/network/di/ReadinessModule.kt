package com.homelab.core.network.di

import com.homelab.core.model.DashboardLimits
import com.homelab.core.network.NetworkClientFactory
import com.homelab.core.network.NetworkTimeoutConfig
import com.homelab.core.network.RetryPolicy
import com.homelab.core.network.api.adguard.AdGuardApi
import com.homelab.core.network.api.litellm.LiteLlmApi
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import kotlinx.serialization.json.Json
import retrofit2.Retrofit

/**
 * Readiness profile of the dashboard: a second `OkHttpClient`/`Retrofit` with short timeouts
 * (3000/5000/3000) and a single-attempt retry policy. The connection-check profile
 * (`TEST_CONNECTION_*`) stays untouched: timeouts live on the client, so both profiles cannot
 * share one instance.
 */
@Module
@InstallIn(SingletonComponent::class)
object ReadinessModule {

    @Provides
    @Singleton
    @Readiness
    fun provideReadinessTimeoutConfig(): NetworkTimeoutConfig = NetworkTimeoutConfig(
        connectMs = DashboardLimits.READINESS_CONNECT_TIMEOUT_MS,
        readMs = DashboardLimits.READINESS_READ_TIMEOUT_MS,
        writeMs = DashboardLimits.READINESS_WRITE_TIMEOUT_MS,
    )

    @Provides
    @Singleton
    @Readiness
    fun provideReadinessRetrofit(
        json: Json,
        @DebugLogging debugLogging: Boolean,
        @Readiness timeouts: NetworkTimeoutConfig,
    ): Retrofit = NetworkClientFactory(
        json = json,
        debugLogging = debugLogging,
        timeouts = timeouts,
    ).retrofit()

    @Provides
    @Singleton
    @Readiness
    fun provideReadinessLiteLlmApi(@Readiness retrofit: Retrofit): LiteLlmApi =
        retrofit.create(LiteLlmApi::class.java)

    @Provides
    @Singleton
    @Readiness
    fun provideReadinessAdGuardApi(@Readiness retrofit: Retrofit): AdGuardApi =
        retrofit.create(AdGuardApi::class.java)

    /** Exactly one attempt per polling tick: [DashboardLimits.MAX_RETRIES] counts attempts. */
    @Provides
    @Singleton
    @Readiness
    fun provideReadinessRetryPolicy(): RetryPolicy = RetryPolicy(maxAttempts = DashboardLimits.MAX_RETRIES)
}
