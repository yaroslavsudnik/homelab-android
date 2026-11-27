package com.homelab.core.network.di

import com.homelab.core.network.NetworkClientFactory
import com.homelab.core.network.NetworkTimeoutConfig
import com.homelab.core.network.api.adguard.AdGuardApi
import com.homelab.core.network.api.litellm.LiteLlmApi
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

    @Provides
    @Singleton
    fun provideLiteLlmApi(retrofit: Retrofit): LiteLlmApi = retrofit.create(LiteLlmApi::class.java)

    @Provides
    @Singleton
    fun provideAdGuardApi(retrofit: Retrofit): AdGuardApi = retrofit.create(AdGuardApi::class.java)
}
