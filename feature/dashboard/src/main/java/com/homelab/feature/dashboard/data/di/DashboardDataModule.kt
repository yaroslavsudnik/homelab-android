package com.homelab.feature.dashboard.data.di

import com.homelab.feature.dashboard.data.DashboardRepositoryRouter
import com.homelab.feature.dashboard.data.DemoDashboardRepository
import com.homelab.feature.dashboard.data.RealDashboardRepository
import com.homelab.feature.dashboard.domain.DashboardRepository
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
abstract class DashboardDataModule {

    @Binds
    @RealImpl
    abstract fun bindRealRepository(implementation: RealDashboardRepository): DashboardRepository

    @Binds
    @DemoImpl
    abstract fun bindDemoRepository(implementation: DemoDashboardRepository): DashboardRepository

    @Binds
    abstract fun bindDashboardRepository(implementation: DashboardRepositoryRouter): DashboardRepository
}
