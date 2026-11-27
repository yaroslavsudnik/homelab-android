package com.homelab.core.network.di

import com.homelab.core.network.RetryPolicy
import com.homelab.core.network.api.adguard.AdGuardApi
import com.homelab.core.network.api.litellm.LiteLlmApi
import com.homelab.core.network.probe.AdGuardProbe
import com.homelab.core.network.probe.LiteLlmProbe
import com.homelab.core.network.probe.ServiceProbe
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import javax.inject.Singleton
import retrofit2.Retrofit

@Module
@InstallIn(SingletonComponent::class)
abstract class ProbesModule {

    @Binds
    @IntoSet
    abstract fun bindLiteLlmProbe(probe: LiteLlmProbe): ServiceProbe

    @Binds
    @IntoSet
    abstract fun bindAdGuardProbe(probe: AdGuardProbe): ServiceProbe
}

@Module
@InstallIn(SingletonComponent::class)
object ProbesProvideModule {

    @Provides
    @Singleton
    fun provideRetryPolicy(): RetryPolicy = RetryPolicy()

    @Provides
    @Singleton
    fun provideLiteLlmApi(retrofit: Retrofit): LiteLlmApi = retrofit.create(LiteLlmApi::class.java)

    @Provides
    @Singleton
    fun provideAdGuardApi(retrofit: Retrofit): AdGuardApi = retrofit.create(AdGuardApi::class.java)
}
