package com.homelab.feature.connection.data.di

import com.homelab.feature.connection.data.ConnectionRepositoryRouter
import com.homelab.feature.connection.data.DemoConnectionRepository
import com.homelab.feature.connection.data.RealConnectionRepository
import com.homelab.feature.connection.domain.ConnectionRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/**
 * Both implementations are always built; the active one is chosen at runtime by the router.
 * A `@Provides` with a boolean qualifier is forbidden on purpose.
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class ConnectionDataModule {

    @Binds
    @RealImpl
    abstract fun bindRealRepository(implementation: RealConnectionRepository): ConnectionRepository

    @Binds
    @DemoImpl
    abstract fun bindDemoRepository(implementation: DemoConnectionRepository): ConnectionRepository

    @Binds
    abstract fun bindConnectionRepository(implementation: ConnectionRepositoryRouter): ConnectionRepository
}
